package com.lighttrace.api.user.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.common.security.UserSessions;
import com.lighttrace.api.common.security.WebSecuritySlice;
import com.lighttrace.api.user.domain.AppUser;
import com.lighttrace.api.user.service.UserService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(MeController.class)
@WebSecuritySlice
class MeControllerTests {

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private UserService userService;

	@MockitoBean
	private UserSessions userSessions;

	@Test
	void meReturnsLoggedInUser() {
		given(userService.get(7L)).willReturn(AppUser.register("github", "583231", "홍길동", Instant.now()));

		var result = mvc.get().uri("/api/v1/me").with(TestLogins.loginAs(7));

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson()
			.isEqualTo("{\"name\": \"홍길동\", \"provider\": \"github\", \"providerName\": \"GitHub\"}");
	}

	@Test
	void meWithoutLoginIsUnauthorizedProblem() {
		var result = mvc.get().uri("/api/v1/me").exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("로그인이 필요합니다");
		// 로그인 페이지로 보내지 않는다. 세션을 만들지 않는지는 AnonymousRequestTests가 확인한다
		assertThat(result.getResponse().getHeader("Location")).isNull();
	}

	@Test
	void withdrawEndsSessionsBeforeDeletingUser() {
		var result = mvc.delete().uri("/api/v1/me").with(TestLogins.loginAs(7)).with(csrf()).exchange();

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		var order = inOrder(userSessions, userService);
		order.verify(userSessions).endAll(7L);
		order.verify(userService).withdraw(7L);
		// 지우는 사이에 다른 기기에서 생긴 세션도 끝낸다
		order.verify(userSessions).endAll(7L);
	}

	@Test
	void withdrawWithoutCsrfTokenIsForbidden() {
		var result = mvc.delete().uri("/api/v1/me").with(TestLogins.loginAs(7));

		assertThat(result).hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		then(userService).shouldHaveNoInteractions();
	}

	@Test
	void withdrawWithoutLoginIsUnauthorized() {
		var result = mvc.delete().uri("/api/v1/me").with(csrf());

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(userService).shouldHaveNoInteractions();
	}

}
