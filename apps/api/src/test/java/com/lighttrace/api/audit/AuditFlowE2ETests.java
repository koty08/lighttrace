package com.lighttrace.api.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.user.service.UserService;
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
// 측정 대상 nginx는 Testcontainers 사설망에 있으므로 api·worker 모두 이 이름만 URL 검사에서 허용한다
@SpringBootTest(properties = "lighttrace.url-policy.allowed-hosts=" + AuditFlowE2ETests.TARGET_SITE)
@AutoConfigureMockMvc
class AuditFlowE2ETests {

	static final String TARGET_SITE = "target-site";

	/** target-site와 같은 nginx지만 허용 목록에 없는 이름 */
	static final String INTERNAL_SITE = "internal-site";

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
				.withNetworkAliases(TARGET_SITE, INTERNAL_SITE)
				.withCopyFileToContainer(MountableFile.forClasspathResource("e2e/site/index.html"),
						"/usr/share/nginx/html/index.html")
				.withCopyFileToContainer(MountableFile.forClasspathResource("e2e/site/default.conf"),
						"/etc/nginx/conf.d/default.conf")
				.waitingFor(Wait.forHttp("/"));
		}

	}

	@Autowired
	private UserService userService;

	/** 측정 요청은 로그인이 필요하다. audit.user_id가 app_user를 참조하므로 실제 사용자로 로그인한다 */
	private long requester;

	@Autowired
	private Network network;

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper jsonMapper;

	private GenericContainer<?> worker;

	/** 측정 요청은 로그인한 사용자만 하므로, 요청할 사용자를 만든다 */
	@BeforeEach
	void registerRequester() {
		requester = userService.loginOrRegister("github", "audit-tests", "측정 테스트").getId();
	}

	/** 큐는 api가 선언하므로, Spring 컨텍스트가 뜬 뒤에 worker를 시작한다 */
	@BeforeEach
	void startWorker() {
		worker = new GenericContainer<>(WORKER_IMAGE).withNetwork(network)
			.withEnv("AMQP_URL", "amqp://lighttrace:lighttrace@rabbitmq:5672")
			.withEnv("URL_ALLOWED_HOSTS", TARGET_SITE)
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
		assertThat(audit.path("scores").path("performance").isNumber()).isTrue();
		assertThat(audit.path("scores").path("performance").asDouble()).isBetween(0.0, 1.0);
		// performance를 요청하면 worker가 세 번 재서 성능 점수가 가운데인 실행을 보낸다
		assertThat(worker.getLogs()).contains("(3/3) performance=");
		// 감점 내역은 카테고리별로 나뉘고, Lighthouse를 한국어 로케일로 실행해 제목이 한국어다
		assertThat(audit.path("lighthouseVersion").asString()).isNotBlank();
		JsonNode accessibility = category(audit, "accessibility");
		assertThat(accessibility.path("title").asString()).isEqualTo("접근성");
		assertThat(accessibility.path("deductions").findValuesAsString("id")).contains("image-alt", "button-name",
				"html-has-lang");
		assertThat(category(audit, "performance").path("metrics").findValuesAsString("id"))
			.contains("largest-contentful-paint");
		// 위반 요소 상세는 따로 조회한다
		var imageAlt = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", id, "image-alt").exchange();
		assertThat(imageAlt).hasStatusOk();
		assertThat(jsonMapper.readTree(imageAlt.getResponse().getContentAsByteArray())
			.path("nodes")
			.path(0)
			.path("selector")
			.asString()).contains("img");
		// 위반 노드 정보(details)가 LHR과 함께 저장된다
		assertThat(jdbc.queryForObject(
				"select jsonb_array_length(lhr -> 'audits' -> 'image-alt' -> 'details' -> 'items')"
						+ " from audit_lhr where audit_id = ?",
				Integer.class, id))
			.isEqualTo(1);
		assertThat(jdbc.queryForObject("select lhr ->> 'finalDisplayedUrl' from audit_lhr where audit_id = ?",
				String.class, id))
			.isEqualTo("http://target-site/");
		// 지표 값은 남기고, hidden 그룹(filmstrip 등)의 details는 버린다
		assertThat(jdbc.queryForObject(
				"select lhr -> 'audits' -> 'largest-contentful-paint' ->> 'numericValue' from audit_lhr where audit_id = ?",
				Double.class, id))
			.isPositive();
		assertThat(jdbc.queryForObject("select lhr -> 'audits' -> 'screenshot-thumbnails' ->> 'id' from audit_lhr"
				+ " where audit_id = ?", String.class, id))
			.isEqualTo("screenshot-thumbnails");
		assertThat(jdbc.queryForObject("select lhr -> 'audits' -> 'screenshot-thumbnails' -> 'details' is null"
				+ " from audit_lhr where audit_id = ?", Boolean.class, id))
			.isTrue();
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

	@Test
	void redirectToInternalAddressEndsAsBlockedUrl() {
		String id = requestAudit("http://target-site/redirect-internal");

		JsonNode audit = awaitFinished(id);

		// 요청한 주소는 허용됐지만 리다이렉트 후 주소(internal-site, 사설망)가 막혀 재시도 없이 FAILED가 된다
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("BLOCKED_URL");
		assertThat(worker.getLogs()).contains("(1/3) BLOCKED_URL").doesNotContain("(2/3) BLOCKED_URL");
		assertThat(jdbc.queryForObject("select count(*) from audit_lhr where audit_id = ?", Integer.class, id))
			.isZero();
	}

	@Test
	void metadataAddressIsRejectedBeforeQueueing() {
		// 테스트(api)는 컨테이너 네트워크 밖이라 internal-site를 해석하지 못하므로, IP로 막히는 주소를 쓴다
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(requester))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"http://169.254.169.254/latest/meta-data/\"}")
			.exchange();

		assertThat(created).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(created).bodyJson()
			.extractingPath("$.errors.url")
			.isEqualTo("내부망이나 로컬 주소로 연결되는 주소는 측정할 수 없습니다");
	}

	private String requestAudit(String url) {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(requester))
			.with(csrf())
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

	private static JsonNode category(JsonNode audit, String id) {
		for (JsonNode category : audit.path("categories")) {
			if (category.path("id").asString().equals(id)) {
				return category;
			}
		}
		throw new AssertionError("카테고리가 없습니다: " + id);
	}

}
