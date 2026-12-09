package com.eduflow.common.message;

/**
 * Keys of the {@code common} area: messages shared by many screens. Texts live in {@code messages-common.properties}.
 *
 * <p>
 * Keep the constants in the same order as the properties file (by type, then by name).
 */
public enum CommonMessageKey implements MessageKey {

	BAD_REQUEST("common.error.badRequest"),
	CONFLICT("common.error.conflict"),
	FORBIDDEN("common.error.forbidden"),
	INTERNAL("common.error.internal"),
	METHOD_NOT_ALLOWED("common.error.methodNotAllowed"),
	NOT_FOUND("common.error.notFound"),
	UNAUTHORIZED("common.error.unauthorized"),
	VALIDATION_FAILED("common.error.validationFailed"),

	INVALID_EMAIL("common.validation.invalidEmail"),
	REQUIRED("common.validation.required"),
	TOO_LONG("common.validation.tooLong");

	private final String code;

	CommonMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}
}
