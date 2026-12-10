package com.lighttrace.api.common.url;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Spring이 만드는 검증기라 {@link PublicUrlPolicy} 빈을 주입받는다. 위반 종류에 따라 메시지를 바꾼다 */
public class PublicUrlValidator implements ConstraintValidator<PublicUrl, String> {

	private final PublicUrlPolicy policy;

	public PublicUrlValidator(PublicUrlPolicy policy) {
		this.policy = policy;
	}

	@Override
	public boolean isValid(String url, ConstraintValidatorContext context) {
		if (url == null || url.isBlank()) {
			return true;
		}
		return policy.check(url).map(violation -> {
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate(violation.message()).addConstraintViolation();
			return false;
		}).orElse(true);
	}

}
