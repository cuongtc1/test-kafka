package com.eduflow.user.auth;

import com.eduflow.common.message.CommonValidation;
import com.eduflow.user.UserValidation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/auth/register} (SCR02). Every new account is a student; admins come from the seed.
 *
 * @param password at most 72 characters: BCrypt only uses the first 72 bytes and Spring Security refuses longer input
 */
public record RegisterRequest(
		@NotBlank(message = CommonValidation.REQUIRED) @Size(max = 100, message = CommonValidation.TOO_LONG) String fullName,
		@NotBlank(message = CommonValidation.REQUIRED) @Email(message = CommonValidation.INVALID_EMAIL)
		@Size(max = 254, message = CommonValidation.TOO_LONG) String email,
		@NotBlank(message = CommonValidation.REQUIRED) @Size(min = 8, message = UserValidation.PASSWORD_TOO_SHORT)
		@Size(max = 72, message = CommonValidation.TOO_LONG) String password) {

	/** Keeps the password out of logs and error reports. */
	@Override
	public String toString() {
		return "RegisterRequest[fullName=" + fullName + ", email=" + email + ", password=***]";
	}
}
