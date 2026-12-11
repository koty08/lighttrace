package com.lighttrace.api.common.security;

import com.lighttrace.api.user.service.LoginUserService;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * {@code @WebMvcTest} 슬라이스에 실제 보안 설정({@link SecurityConfig})을 띄운다. 슬라이스는 이 설정을 스스로 찾지 않아, 빼면
 * Spring Boot 기본 설정(모든 요청 인증, 폼 로그인)이 적용된다. OAuth 사용자 정보 조회는 로그인 흐름에서만 쓰므로 가짜로 둔다.
 * 로그인한 요청은 {@link TestLogins#loginAs(long)}로 흉내 낸다.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(SecurityConfig.class)
@MockitoBean(types = LoginUserService.class)
public @interface WebSecuritySlice {

}
