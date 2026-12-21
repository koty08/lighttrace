package com.lighttrace.api.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.user.service.UserService;
import com.lighttrace.api.MessageSchemas;
import com.lighttrace.api.TestcontainersConfiguration;
import com.lighttrace.api.common.config.AmqpConfig;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.GetResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * api 쪽 측정 흐름을 실제 PostgreSQL·RabbitMQ로 확인한다. worker 대신 테스트가 audit.request를 꺼내고 audit.result를
 * 발행한다. 실제 worker까지 띄우는 흐름은 {@code AuditFlowE2ETests}.
 */
@Tag("integration")
// 측정 대상 example.com의 DNS 조회에 테스트가 묶이지 않게 URL 검사를 건너뛴다. 검사 자체는 PublicUrlPolicyTests
@SpringBootTest(properties = "lighttrace.url-policy.allowed-hosts=example.com")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuditApiIntegrationTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	/** worker가 잘라 보내는 LHR과 같은 모양의 예시 */
	private static final String LHR = """
			{
			  "lighthouseVersion": "13.7.0",
			  "categories": { "accessibility": { "id": "accessibility", "title": "접근성", "score": 0.41,
			    "auditRefs": [{ "id": "image-alt", "weight": 10 }, { "id": "html-has-lang", "weight": 7 }] } },
			  "audits": {
			    "image-alt": { "id": "image-alt", "title": "Image elements do not have [alt] attributes",
			      "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "body > img", "snippet": "<img>" } }] } },
			    "html-has-lang": { "id": "html-has-lang", "title": "<html> has [lang]", "score": 1,
			      "scoreDisplayMode": "binary" }
			  }
			}
			""";

	/** 성능 지표와 원인 audit. 원인 audit을 고르는 jsonb 쿼리를 실제 PostgreSQL에서 확인한다 */
	private static final String PERFORMANCE_LHR = """
			{
			  "lighthouseVersion": "13.7.0",
			  "categories": { "performance": { "id": "performance", "title": "성능", "score": 0.3,
			    "auditRefs": [
			      { "id": "first-contentful-paint", "weight": 10, "group": "metrics", "acronym": "FCP" },
			      { "id": "render-blocking-insight", "weight": 0, "group": "insights" },
			      { "id": "lcp-breakdown-insight", "weight": 0, "group": "insights" }] } },
			  "audits": {
			    "first-contentful-paint": { "id": "first-contentful-paint", "title": "FCP", "score": 0.3,
			      "scoreDisplayMode": "numeric", "numericValue": 3100, "displayValue": "3.1초" },
			    "render-blocking-insight": { "id": "render-blocking-insight", "title": "렌더링 차단 요청", "score": 0,
			      "scoreDisplayMode": "metricSavings", "metricSavings": { "FCP": 1850, "LCP": 0 },
			      "details": { "type": "table", "headings": [{ "key": "url", "valueType": "url", "label": "URL" }],
			        "items": [{ "url": "https://example.com/a.css" }] } },
			    "lcp-breakdown-insight": { "id": "lcp-breakdown-insight", "title": "LCP 분석", "score": 1,
			      "scoreDisplayMode": "informative", "metricSavings": { "LCP": 0 },
			      "details": { "type": "list", "items": [
			        { "type": "node", "selector": "img.hero", "snippet": "<img class=\\"hero\\">" }] } }
			  }
			}
			""";

	@Autowired
	private UserService userService;

	/** 측정 요청은 로그인이 필요하다. audit.user_id가 app_user를 참조하므로 실제 사용자로 로그인한다 */
	private long requester;

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private AmqpAdmin amqpAdmin;

	@Autowired
	private CachingConnectionFactory connectionFactory;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper jsonMapper;

	@BeforeEach
	void registerRequester() {
		requester = userService.loginOrRegister("github", "audit-tests", "측정 테스트").getId();
	}

	@BeforeEach
	void purgeRequests() {
		amqpAdmin.purgeQueue(AmqpConfig.REQUEST_QUEUE, false);
	}

	@Test
	void requestIsPublishedAndSuccessResultIsStored() {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(requester))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();
		assertThat(created).hasStatus(HttpStatus.ACCEPTED);
		String id = json(created.getResponse().getContentAsByteArray()).path("id").asString();
		assertThat(created).hasHeader("Location", "http://localhost/api/v1/audits/" + id);

		// audit.request가 스키마를 따르고, jobId가 응답의 id와 같다
		String request = receiveRequest();
		MessageSchemas.assertValid("audit.request", request);
		JsonNode requestJson = json(request);
		assertThat(requestJson.path("jobId").asString()).isEqualTo(id);
		assertThat(requestJson.path("url").asString()).isEqualTo("https://example.com");
		assertThat(requestJson.path("categories").toString()).isEqualTo("[\"performance\",\"accessibility\"]");
		assertThat(Instant.parse(requestJson.path("requestedAt").asString())).isNotNull();

		publishResult(successResult(id, 0.78, LHR));

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(audit.path("scores").path("accessibility").asDouble()).isEqualTo(0.78);
		assertThat(audit.path("measuredAt").asString()).isEqualTo("2026-12-08T09:01:12Z");
		assertThat(audit.path("lighthouseVersion").asString()).isEqualTo("13.7.0");
		JsonNode accessibility = audit.path("categories").path(0);
		assertThat(accessibility.path("id").asString()).isEqualTo("accessibility");
		assertThat(accessibility.path("passedCount").asInt()).isEqualTo(1);
		assertThat(accessibility.path("deductions")).hasSize(1);
		assertThat(accessibility.path("deductions").path(0).path("id").asString()).isEqualTo("image-alt");
		assertThat(accessibility.path("deductions").path(0).path("deduction").asDouble())
			.isCloseTo(100.0 * 10 / 17, within(1e-9));
		assertThat(accessibility.path("deductions").path(0).path("nodeCount").asInt()).isEqualTo(1);
		// 접근성 audit은 KWCAG 매핑의 제목과 검사항목을 쓰고, 검사항목 33개의 상태를 함께 계산한다
		assertThat(accessibility.path("deductions").path(0).path("title").asString())
			.isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		assertThat(accessibility.path("deductions").path(0).path("kwcag").path("items").path(0).path("id").asString())
			.isEqualTo("5.1.1");
		JsonNode kwcag = audit.path("kwcag");
		assertThat(kwcag.path("standard").path("id").asString()).isEqualTo("KS X OT0003:2022");
		assertThat(kwcag.path("lighthouseMajorMatches").asBoolean()).isTrue();
		JsonNode firstItem = kwcag.path("principles").path(0).path("guidelines").path(0).path("items").path(0);
		assertThat(firstItem.path("id").asString()).isEqualTo("5.1.1");
		assertThat(firstItem.path("status").asString()).isEqualTo("VIOLATION");
		// LHR이 문자열이 아니라 jsonb 객체로 저장된다
		assertThat(jdbc.queryForObject(
				"select lhr -> 'audits' -> 'image-alt' -> 'details' -> 'items' -> 0 -> 'node' ->> 'selector'"
						+ " from audit_lhr where audit_id = ?",
				String.class, id))
			.isEqualTo("body > img");
	}

	@Test
	void duplicateResultKeepsFirstResult() {
		String id = createAudit();
		publishResult(successResult(id, 0.78, LHR));
		awaitCompleted(id);

		publishResult(successResult(id, 0.5, "{\"lighthouseVersion\": \"duplicate\"}"));
		publishResult(failedResult(id));
		// 리스너는 메시지를 순서대로 하나씩 처리하므로, 뒤에 보낸 측정이 끝나면 앞의 중복도 처리된 것이다
		String marker = createAudit();
		publishResult(successResult(marker, 1.0, null));
		awaitCompleted(marker);

		JsonNode audit = getAudit(id);
		assertThat(audit.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(audit.path("scores").path("accessibility").asDouble()).isEqualTo(0.78);
		assertThat(jdbc.queryForObject("select lhr ->> 'lighthouseVersion' from audit_lhr where audit_id = ?",
				String.class, id))
			.isEqualTo("13.7.0");
	}

	@Test
	void failedResultMarksAuditFailed() {
		String id = createAudit();

		publishResult(failedResult(id));

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("scores").isNull()).isTrue();
		assertThat(audit.path("error").path("code").asString()).isEqualTo("BLOCKED_URL");
		assertThat(audit.path("error").path("message").asString()).isEqualTo("사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다");
	}

	@Test
	void failedResultAfterWorkerRetriesKeepsErrorCode() {
		String id = createAudit();
		String json = """
				{"version": 1, "jobId": "%s", "status": "FAILED",
				 "error": {"code": "TIMEOUT", "message": "측정이 120000ms 안에 끝나지 않았습니다"},
				 "measuredAt": "2026-12-08T09:07:00Z"}
				""".formatted(id);
		MessageSchemas.assertValid("audit.result", json);

		publishResult(json);

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("TIMEOUT");
	}

	@Test
	void rejectedRequestIsDeadLetteredAndMarksAuditFailed() throws Exception {
		String id = createAuditWithoutReceiving();

		// worker가 처리할 수 없는 작업을 nack(requeue=false)한 경우
		withChannel(channel -> {
			GetResponse delivery = awaitRequest(channel);
			channel.basicNack(delivery.getEnvelope().getDeliveryTag(), false, false);
		});

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("MEASUREMENT_ABORTED");
	}

	@Test
	void requestReturnedRepeatedlyIsDeadLetteredAfterDeliveryLimit() throws Exception {
		String id = createAuditWithoutReceiving();

		// worker가 ack하지 못하고 죽으면(채널이 닫히면) 작업이 큐로 돌아온다. delivery-limit 2면 세 번까지 전달된다
		for (int delivery = 1; delivery <= AmqpConfig.DELIVERY_LIMIT + 1; delivery++) {
			assertThat(getAudit(id).path("status").asString()).as("before delivery %d", delivery)
				.isEqualTo("PENDING");
			withChannel(channel -> awaitRequest(channel));
		}

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("MEASUREMENT_ABORTED");
		assertThat(amqpAdmin.getQueueInfo(AmqpConfig.REQUEST_QUEUE).getMessageCount()).isZero();
	}

	@Test
	void invalidResultIsDeadLetteredAndMarksAuditFailed() {
		String id = createAudit();

		publishResult("{\"version\": 2, \"jobId\": \"" + id + "\"}");

		JsonNode audit = awaitCompleted(id);
		assertThat(audit.path("status").asString()).isEqualTo("FAILED");
		assertThat(audit.path("error").path("code").asString()).isEqualTo("RESULT_REJECTED");
	}

	@Test
	void listenerKeepsWorkingAfterUnknownOrInvalidResults() {
		// 없는 jobId, 지원하지 않는 버전, JSON이 아닌 본문
		publishResult(successResult("01JF3K8Z5Q9X7V2M4N6P8R0T1W", 0.9, null));
		publishResult("{\"version\": 2, \"jobId\": \"01JF3K8Z5Q9X7V2M4N6P8R0T1W\"}");
		publishResult("not json");

		String id = createAudit();
		publishResult(successResult(id, 0.9, null));

		assertThat(awaitCompleted(id).path("status").asString()).isEqualTo("COMPLETED");
	}

	@Test
	void lighthouseAuditDetailIsReadFromStoredLhr() {
		String id = createAudit();
		publishResult(successResult(id, 0.41, LHR));
		awaitCompleted(id);

		var result = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", id, "image-alt").exchange();

		assertThat(result).hasStatusOk();
		JsonNode detail = json(result.getResponse().getContentAsByteArray());
		// 접근성 audit이라 KWCAG 매핑의 제목과 검사항목이 붙는다 (설명은 Lighthouse 것)
		assertThat(detail.path("title").asString()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		assertThat(detail.path("kwcag").path("items").path(0).path("id").asString()).isEqualTo("5.1.1");
		assertThat(detail.path("nodes").path(0).path("selector").asString()).isEqualTo("body > img");
		assertThat(detail.path("nodes").path(0).path("snippet").asString()).isEqualTo("<img>");
		// 측정 결과에 없는 audit, 결과가 아직 없는 측정, 없는 측정은 404
		assertThat(mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", id, "no-such-audit"))
			.hasStatus(HttpStatus.NOT_FOUND)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		String pending = createAudit();
		assertThat(mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", pending, "image-alt"))
			.hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get()
			.uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", "01JF3K8Z5Q9X7V2M4N6P8R0T1W", "image-alt"))
			.hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void metricDetailListsContributorsFromStoredLhr() {
		String id = createAudit();
		publishResult(successResult(id, 0.3, PERFORMANCE_LHR));
		awaitCompleted(id);

		var metric = mvc.get()
			.uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", id, "first-contentful-paint")
			.exchange();

		assertThat(metric).hasStatusOk();
		JsonNode contributors = json(metric.getResponse().getContentAsByteArray()).path("contributors");
		assertThat(contributors.path("acronym").asString()).isEqualTo("FCP");
		assertThat(contributors.path("recorded").asBoolean()).isTrue();
		// LCP에만 걸린 lcp-breakdown-insight는 FCP의 원인이 아니다
		assertThat(contributors.path("audits")).hasSize(1);
		assertThat(contributors.path("audits").path(0).path("id").asString()).isEqualTo("render-blocking-insight");
		assertThat(contributors.path("audits").path(0).path("savings").asDouble()).isEqualTo(1850);

		// 지표가 아닌 audit은 원인 목록이 없고, list 안에 표 없이 놓인 요소도 nodes에 담긴다
		var breakdown = mvc.get()
			.uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", id, "lcp-breakdown-insight")
			.exchange();
		JsonNode detail = json(breakdown.getResponse().getContentAsByteArray());
		assertThat(detail.path("contributors").isNull()).isTrue();
		assertThat(detail.path("nodes").path(0).path("selector").asString()).isEqualTo("img.hero");
		// 성능 audit은 Lighthouse 제목 그대로이고 KWCAG 검사항목이 없다
		assertThat(detail.path("title").asString()).isEqualTo("LCP 분석");
		assertThat(detail.path("kwcag").isNull()).isTrue();
	}

	@Test
	void getUnknownAuditReturnsNotFound() {
		assertThat(mvc.get().uri("/api/v1/audits/{id}", "01JF3K8Z5Q9X7V2M4N6P8R0T1W"))
			.hasStatus(HttpStatus.NOT_FOUND)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
	}

	private String createAudit() {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(requester))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();
		assertThat(created).hasStatus(HttpStatus.ACCEPTED);
		String id = json(created.getResponse().getContentAsByteArray()).path("id").asString();
		receiveRequest();
		return id;
	}

	private String createAuditWithoutReceiving() {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(requester))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();
		assertThat(created).hasStatus(HttpStatus.ACCEPTED);
		return json(created.getResponse().getContentAsByteArray()).path("id").asString();
	}

	/** 수동 ack 채널에서 audit.request 하나를 받는다. ack하지 않은 채 채널이 닫히면 큐로 돌아간다 */
	private static GetResponse awaitRequest(Channel channel) {
		GetResponse delivery = await().atMost(TIMEOUT).until(() -> channel.basicGet(AmqpConfig.REQUEST_QUEUE, false),
				response -> response != null);
		MessageSchemas.assertValid("audit.request", new String(delivery.getBody(), StandardCharsets.UTF_8));
		return delivery;
	}

	/**
	 * worker처럼 별도 연결을 열어 쓰고, 끝나면 닫는다. Spring의 캐시 연결은 close()해도 실제로 닫히지 않아 ack하지 않은
	 * 메시지가 돌아가지 않으므로, RabbitMQ 클라이언트 연결을 직접 쓴다.
	 */
	private void withChannel(ChannelCallback callback) throws Exception {
		try (Connection connection = connectionFactory.getRabbitConnectionFactory().newConnection();
				Channel channel = connection.createChannel()) {
			callback.run(channel);
		}
	}

	@FunctionalInterface
	private interface ChannelCallback {

		void run(Channel channel) throws Exception;

	}

	private String receiveRequest() {
		Message message = rabbitTemplate.receive(AmqpConfig.REQUEST_QUEUE, TIMEOUT.toMillis());
		assertThat(message).as("audit.request message").isNotNull();
		return new String(message.getBody(), StandardCharsets.UTF_8);
	}

	/** worker처럼 타입 헤더 없이 JSON 본문만 보낸다 */
	private void publishResult(String json) {
		Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
			.setContentType(MediaType.APPLICATION_JSON_VALUE)
			.build();
		rabbitTemplate.send(AmqpConfig.EXCHANGE, AmqpConfig.RESULT_QUEUE, message);
	}

	private static String successResult(String jobId, double accessibility, String lhr) {
		String json = """
				{"version": 1, "jobId": "%s", "status": "SUCCESS", "scores": {"accessibility": %s},%s
				 "measuredAt": "2026-12-08T09:01:12Z"}
				""".formatted(jobId, accessibility, lhr == null ? "" : " \"lhr\": " + lhr + ",");
		MessageSchemas.assertValid("audit.result", json);
		return json;
	}

	private static String failedResult(String jobId) {
		String json = MessageSchemas.read("examples/audit.result/valid/failed.json")
			.replace("01JF3K8Z5Q9X7V2M4N6P8R0T1W", jobId);
		MessageSchemas.assertValid("audit.result", json);
		return json;
	}

	private JsonNode awaitCompleted(String id) {
		return await().atMost(TIMEOUT)
			.until(() -> getAudit(id), audit -> !audit.path("status").asString().equals("PENDING"));
	}

	private JsonNode getAudit(String id) {
		var result = mvc.get().uri("/api/v1/audits/{id}", id).exchange();
		assertThat(result).hasStatusOk();
		return json(result.getResponse().getContentAsByteArray());
	}

	private JsonNode json(byte[] body) {
		return jsonMapper.readTree(body);
	}

	private JsonNode json(String body) {
		return jsonMapper.readTree(body);
	}

}
