package com.lighttrace.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.TestcontainersConfiguration;
import com.lighttrace.api.audit.service.AuditResult;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.config.AmqpConfig;
import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.user.domain.AppUser;
import com.lighttrace.api.user.service.UserService;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * 계정을 실제 PostgreSQL로 확인한다: Flyway 스키마, 측정과 사용자 연결, 측정 기록, 탈퇴, 세션(Spring Session JDBC). OAuth 흐름은 거치지 않고
 * 로그인한 principal을 넣는다 ({@link TestLogins}).
 */
@Tag("integration")
// AuditApiIntegrationTests와 같은 설정이라 컨테이너를 함께 쓴다
@SpringBootTest(properties = "lighttrace.url-policy.allowed-hosts=example.com")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserAccountIntegrationTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private UserService userService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private FindByIndexNameSessionRepository<?> sessions;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private AmqpAdmin amqpAdmin;

	@AfterEach
	void purgeRequests() {
		// 이 테스트는 worker 역할을 하지 않는다. 발행된 요청이 다른 테스트에 섞이지 않게 비운다
		amqpAdmin.purgeQueue(AmqpConfig.REQUEST_QUEUE, false);
	}

	@Test
	void firstLoginRegistersAndNextLoginUpdatesName() {
		AppUser registered = userService.loginOrRegister("github", "1001", "옛 이름");
		AppUser again = userService.loginOrRegister("github", "1001", "새 이름");

		assertThat(again.getId()).isEqualTo(registered.getId());
		assertThat(again.getDisplayName()).isEqualTo("새 이름");
		assertThat(again.getLastLoginAt()).isAfterOrEqualTo(registered.getLastLoginAt());
		// 같은 고유 ID라도 공급자가 다르면 다른 사용자다
		assertThat(userService.loginOrRegister("google", "1001", "옛 이름").getId()).isNotEqualTo(registered.getId());
	}

	@Test
	void auditRequestedWhileLoggedInBelongsToUser() {
		long userId = userService.loginOrRegister("github", "1002", "측정자").getId();

		String mine = requestAudit(TestLogins.loginAs(userId));

		assertThat(ownerOf(mine)).isEqualTo(userId);
	}

	@Test
	void historyListsOnlyMyAuditsNewestFirst() {
		long userId = userService.loginOrRegister("github", "1010", "기록").getId();
		long otherId = userService.loginOrRegister("github", "1011", "다른 사람").getId();
		String older = requestAudit(TestLogins.loginAs(userId));
		requestAudit(TestLogins.loginAs(otherId));
		String newer = requestAudit(TestLogins.loginAs(userId));
		jdbc.update("update audit set status = 'COMPLETED', accessibility_score = 0.91 where id = ?", older);

		var result = mvc.get().uri("/api/v1/me/audits").with(TestLogins.loginAs(userId));

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$[*].id").asArray().containsExactly(newer, older);
		assertThat(result).bodyJson().extractingPath("$[*].status").asArray().containsExactly("PENDING", "COMPLETED");
		assertThat(result).bodyJson().extractingPath("$[1].accessibilityScore").isEqualTo(0.91);
	}

	@Test
	void historyKeepsOnlyTwentyMostRecent() {
		long userId = userService.loginOrRegister("github", "1012", "많이 잰 사람").getId();
		for (int i = 0; i < 21; i++) {
			jdbc.update("""
					insert into audit (id, url, status, requested_at, user_id)
					values (?, 'https://example.com', 'COMPLETED', timestamptz '2026-12-01T00:00:00Z' + ? * interval '1 minute', ?)
					""", "HISTORY-LIMIT-%02d".formatted(i), i, userId);
		}

		var result = mvc.get().uri("/api/v1/me/audits").with(TestLogins.loginAs(userId));

		assertThat(result).bodyJson().extractingPath("$.length()").isEqualTo(20);
		assertThat(result).bodyJson().extractingPath("$[0].id").isEqualTo("HISTORY-LIMIT-20");
		assertThat(result).bodyJson().extractingPath("$[19].id").isEqualTo("HISTORY-LIMIT-01");
	}

	@Test
	void removingFromHistoryKeepsReportAndLaterResult() {
		long userId = userService.loginOrRegister("github", "1013", "지우는 사람").getId();
		String auditId = requestAudit(TestLogins.loginAs(userId));

		assertThat(removeFromHistory(auditId, userId)).hasStatus(HttpStatus.NO_CONTENT);
		// 두 번 지워도 같다
		assertThat(removeFromHistory(auditId, userId)).hasStatus(HttpStatus.NO_CONTENT);
		// 측정 중에 지웠어도 결과는 저장되고 리포트 링크는 열린다
		auditService.applyResult(new AuditResult.Succeeded(auditId, Map.of("accessibility", 0.8), null, Instant.now()));

		var report = mvc.get().uri("/api/v1/audits/{id}", auditId);
		assertThat(report).hasStatusOk();
		assertThat(report).bodyJson().extractingPath("$.status").isEqualTo("COMPLETED");
		// 결과가 왔다고 기록에 돌아오지 않는다
		var history = mvc.get().uri("/api/v1/me/audits").with(TestLogins.loginAs(userId));
		assertThat(history).bodyJson().extractingPath("$").asArray().isEmpty();
	}

	@Test
	void cannotRemoveAuditOfAnotherUser() {
		long ownerId = userService.loginOrRegister("github", "1014", "주인").getId();
		long otherId = userService.loginOrRegister("github", "1015", "남").getId();
		String auditId = requestAudit(TestLogins.loginAs(ownerId));

		assertThat(removeFromHistory(auditId, otherId)).hasStatus(HttpStatus.NOT_FOUND);

		var history = mvc.get().uri("/api/v1/me/audits").with(TestLogins.loginAs(ownerId));
		assertThat(history).bodyJson().extractingPath("$[*].id").asArray().containsExactly(auditId);
	}

	@Test
	void meReturnsStoredUser() {
		long userId = userService.loginOrRegister("google", "1003", "Kim").getId();

		var result = mvc.get().uri("/api/v1/me").with(TestLogins.loginAs(userId));

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.name").isEqualTo("Kim");
		assertThat(result).bodyJson().extractingPath("$.providerName").isEqualTo("Google");
	}

	@Test
	void withdrawKeepsAuditsWithoutOwnerAndEndsAllSessions() {
		long userId = userService.loginOrRegister("github", "1004", "떠나는 사람").getId();
		String auditId = requestAudit(TestLogins.loginAs(userId));
		// 다른 기기 두 곳의 로그인 세션
		saveSessionOf(userId);
		saveSessionOf(userId);
		assertThat(sessions.findByPrincipalName(Long.toString(userId))).hasSize(2);

		var result = mvc.delete().uri("/api/v1/me").with(TestLogins.loginAs(userId)).with(csrf());

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(jdbc.queryForObject("select count(*) from app_user where id = ?", Integer.class, userId)).isZero();
		assertThat(sessions.findByPrincipalName(Long.toString(userId))).isEmpty();
		// 측정과 리포트 링크는 남는다
		assertThat(ownerOf(auditId)).isNull();
		assertThat(mvc.get().uri("/api/v1/audits/{id}", auditId)).hasStatusOk();
	}

	@Test
	void sessionCookieIsRewrittenOnEveryRequestSoLoginSlides() {
		String sessionId = saveSessionOf(1005);
		// Spring Session은 세션 ID를 Base64로 쿠키에 담는다
		var cookie = new Cookie("SESSION",
				Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8)));

		var result = mvc.get().uri("/api/v1/auth/providers").cookie(cookie).exchange();

		// 세션 ID가 그대로여도 쿠키의 Max-Age(14일)를 이 요청부터 다시 센다
		assertThat(result.getResponse().getHeaders("Set-Cookie"))
			.anySatisfy(header -> assertThat(header).startsWith("SESSION=" + cookie.getValue())
				.contains("Max-Age=" + Duration.ofDays(14).toSeconds())
				.contains("HttpOnly")
				.contains("SameSite=Lax"));
	}

	private String requestAudit(RequestPostProcessor login) {
		var created = mvc.post()
			.uri("/api/v1/audits")
			.with(login)
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();
		assertThat(created).hasStatus(HttpStatus.ACCEPTED);
		return jsonMapper.readTree(created.getResponse().getContentAsByteArray()).path("id").asString();
	}

	private MvcTestResult removeFromHistory(String auditId, long userId) {
		return mvc.delete()
			.uri("/api/v1/me/audits/{id}", auditId)
			.with(TestLogins.loginAs(userId))
			.with(csrf())
			.exchange();
	}

	private Long ownerOf(String auditId) {
		return jdbc.queryForObject("select user_id from audit where id = ?", Long.class, auditId);
	}

	private String saveSessionOf(long userId) {
		return saveSession(sessions, Long.toString(userId));
	}

	private static <S extends Session> String saveSession(FindByIndexNameSessionRepository<S> repository,
			String principalName) {
		S session = repository.createSession();
		session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, principalName);
		repository.save(session);
		return session.getId();
	}

}
