package com.eduflow.common.message;

/**
 * Bean Validation message templates for the {@code common.validation.*} keys.
 *
 * <p>
 * Annotation attributes need compile-time constants, so an enum constant cannot be used there. Use these instead:
 *
 * <pre>
 * &#64;NotBlank(message = CommonValidation.REQUIRED)
 * &#64;Size(max = 120, message = CommonValidation.TOO_LONG)
 * </pre>
 *
 * <p>
 * Each constant must wrap a key declared in {@link CommonMessageKey} ({@code CommonValidationTest} checks this).
 */
public final class CommonValidation {

	public static final String INVALID_EMAIL = "{common.validation.invalidEmail}";
	public static final String REQUIRED = "{common.validation.required}";
	public static final String TOO_LONG = "{common.validation.tooLong}";

	private CommonValidation() {
	}
}
