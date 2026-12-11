package com.lighttrace.api.common.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 로그인한 사용자의 ID(app_user.id)를 넣는다. 타입이 {@code long}이면 로그인이 필요하고(없으면 401),
 * {@code Long}이면 로그인하지 않았을 때 null이다. OpenAPI 문서에는 나오지 않는다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUserId {

}
