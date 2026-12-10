package com.eduflow.user;

/**
 * Bean Validation message templates for the {@code *.validation.*} keys of {@link UserMessageKey}. Annotation
 * attributes need compile-time constants, so the enum cannot be used there directly.
 */
public final class UserValidation {

	public static final String PASSWORD_TOO_SHORT = "{register.validation.passwordTooShort}";

	private UserValidation() {
	}
}
