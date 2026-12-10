package com.eduflow.user.auth;

import com.eduflow.common.security.Role;
import java.util.UUID;

/**
 * Answer of a successful login. The frontend sends {@code accessToken} as {@code Authorization: Bearer <token>} and
 * uses {@code user.role} to pick the start page.
 *
 * @param expiresIn seconds until the token expires
 */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, User user) {

	public record User(UUID id, String email, String fullName, Role role) {
	}
}
