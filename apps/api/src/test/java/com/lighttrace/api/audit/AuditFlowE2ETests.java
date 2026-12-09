package com.lighttrace.api.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.lighttrace.api.TestcontainersConfiguration;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.output.Slf4jLogConsumer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 측정 흐름 전체를 실제 worker 컨테이너(Node + Chromium + Lighthouse)로 확인한다.
 *
 * <pre>
 * 테스트(MockMvc) → api → audit.request → worker 컨테이너 → nginx(측정 대상 페이지)
 *                    ↑                         │
 *                    └──── audit.result ───────┘
 * </pre>
 *
 * worker 이미지는 {@code ./gradlew e2eTest}가 buildWorkerImage 태스크로 먼저 빌드한다. 인프라 컨테이너는 Spring 빈으로
 * 두어, 컨텍스트가 닫힐 때(리스너가 멈춘 뒤) 함께 내려가게 한다.
 */
@Tag("e2e")
@SpringBootTest
@AutoConfigureMockMvc
class AuditFlowE2ETests {

	private static final String WORKER_IMAGE = System.getProperty("lighttrace.e2e.worker-image",
			"lighttrace-worker:e2e");

	@TestConfiguration(proxyBeanMethods = false)
	static class Containers {

		@Bean(destroyMethod = "close")
		Network network() {
			return Network.newNetwork();
		}

		@Bean
		@ServiceConnection
		PostgreSQLContainer postgresContainer() {
			return new PostgreSQLContainer(TestcontainersConfiguration.POSTGRES_IMAGE);
		}

		// worker가 다른 컨테이너에서 접속하므로 guest(로컬 전용 계정) 대신 계정을 따로 만든다
		@Bean
		@ServiceConnection
		RabbitMQContainer rabbitContainer(Network network) {
			return new RabbitMQContainer(TestcontainersConfiguration.RABBITMQ_IMAGE).withAdminUser("lighttrace")
				.withAdminPassword("lighttrace")
				.withNetwork(network)
				.withNetworkAliases("rabbitmq");
		}

		@Bean
		GenericContainer<?> siteContainer(Network network) {
			return new GenericContainer<>("nginx:alpine").withNetwork(network)
				.withNetworkAliases("target-site")
				.withCopyFileToContainer(MountableFile.forClasspathResource("e2e/site/index.html"),
						"/usr/share/nginx/html/index.html")
				.withCopyFileToContainer(MountableFile.forClasspathResource("e2e/site/default.conf"),
						"/etc/nginx/conf.d/default.conf")
				.waitingFor(Wait.forHttp("/"));
		}

	}

	@Autowired
	private Network network;

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper jsonMapper;

	private GenericContainer<?> worker;

	/** 큐는 api가 선언하므로, Spring 컨텍스트가 뜬 뒤에 worker를 시작한다 */
	@BeforeEach
	void startWorker() {
		worker = new GenericContainer<>(WORKER_IMAGE).withNetwork(network)
			.withEnv("AMQP_URL", "amqp://lighttrace:lighttrace@rabbitmq:5672")
			.withSharedMemorySize(512L * 1024 * 1024)
			.withLogConsumer(new Slf4jLogConsumer(LoggerFactory.getLogger("worker")))
			.waitingFor(Wait.forLogMessage(".*consuming audit\\.request.*", 1)
				.withStartupTimeout(Duration.ofMinutes(1)));
		worker.start();
	}

	@AfterEach
	void stopWorker() {
		worker.stop();
	}

	@Test
	void auditsPageThroughRealWorker() {
		String id = requestAudit("http://target-site/");

		JsonNode audit = awaitFinished(id);

		assertThat(audit.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(audit.path("scores").path("accessibility").asDouble()).isGreaterThanOrEqualTo(0).isLessThan(1);
		assertThat(audit.path("audits").findValuesAsString("id")).contains("image-alt", "button-name",
				"html-has-lang");
		// 위반 노드 정보(details)가 LHR과 함께 저장된다
		assertThat(jdbc.queryForObject(
				"select jsonb_array_length(lhr -> 'audits' -> 'image-alt' -> 'details' -> 'items')"
						+ " from audit_lhr where audit_id = ?",
				Integer.class, id))
			.isEqualTo(1);
		assertThat(jdbc.queryForObject("select lhr ->> 'finalDisplayedUrl' from audit_lhr where audit_id = ?",
				String.class, id))
			.isEqualTo("http://target-site/");
	}

	@Test
	void pageThatKeepsFailingEndsAsFailedWithLighthouseError() {
		String id = requestAudit("http://target-site/broken");

		JsonNode audit = awaitFinished(id);

		// worker가 같은 작업 안에서 세 번 실행한 뒤 Lighthouse의 원인 코드를 담아 FAILED로 보낸다
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("ERRORED_DOCUMENT_REQUEST");
		assertThat(worker.getLogs()).contains("(3/3) ERRORED_DOCUMENT_REQUEST");
	}

	private String requestAudit(String url) {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"" + url + "\"}")
			.exchange();
		assertThat(created).hasStatus(HttpStatus.ACCEPTED);
		return jsonMapper.readTree(created.getResponse().getContentAsByteArray()).path("id").asString();
	}

	private JsonNode awaitFinished(String id) {
		return await().atMost(Duration.ofMinutes(3))
			.pollInterval(Duration.ofSeconds(2))
			.until(() -> getAudit(id), a -> !a.path("status").asString().equals("PENDING"));
	}

	private JsonNode getAudit(String id) {
		var result = mvc.get().uri("/api/v1/audits/{id}", id).exchange();
		assertThat(result).hasStatusOk();
		return jsonMapper.readTree(result.getResponse().getContentAsByteArray());
	}

}
