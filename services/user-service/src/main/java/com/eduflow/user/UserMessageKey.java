package com.eduflow.user;

import com.eduflow.common.message.MessageKey;

/** The message keys of user-service. Their texts live in {@code messages.properties}. */
public enum UserMessageKey implements MessageKey {

	LOGIN_BAD_CREDENTIALS("login.error.badCredentials"),

	REGISTER_EMAIL_TAKEN("register.error.emailTaken"),
	REGISTER_CREATED("register.success.created"),
	REGISTER_PASSWORD_TOO_SHORT("register.validation.passwordTooShort");

	private final String code;

	UserMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}
}
