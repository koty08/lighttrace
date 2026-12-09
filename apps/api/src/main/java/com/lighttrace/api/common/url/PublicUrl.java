package com.lighttrace.api.common.url;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 서버가 열어도 되는 공개 http/https 주소여야 한다 ({@link PublicUrlPolicy}). null과 빈 값은 통과한다 ({@code @NotBlank}가
 * 맡는다).
 */
@Documented
@Constraint(validatedBy = PublicUrlValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicUrl {

	String message() default "측정할 수 없는 주소입니다";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
