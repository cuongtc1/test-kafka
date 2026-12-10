package com.eduflow.user.auth;

import com.eduflow.common.message.CommonValidation;
import jakarta.validation.constraints.NotBlank;

/**
 * Body of {@code POST /api/auth/login} (SCR01). No format or length rules: a wrong value simply fails to log in.
 */
public record LoginRequest(@NotBlank(message = CommonValidation.REQUIRED) String email,
		@NotBlank(message = CommonValidation.REQUIRED) String password) {

	/** Keeps the password out of logs and error reports. */
	@Override
	public String toString() {
		return "LoginRequest[email=" + email + ", password=***]";
	}
}
