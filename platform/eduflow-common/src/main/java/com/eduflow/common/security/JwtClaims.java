package com.eduflow.common.security;

/**
 * The claims of an EduFlow access token: the contract between user-service, which issues the token, and every service
 * that reads it. The standard {@code sub} claim holds the user id (a UUID).
 *
 * <pre>
 * { "iss": "eduflow", "sub": "8d1f...", "email": "an@example.com", "name": "An Nguyen",
 *   "roles": ["STUDENT"], "iat": 1765268130, "exp": 1765271730 }
 * </pre>
 */
public final class JwtClaims {

	public static final String EMAIL = "email";
	public static final String NAME = "name";
	public static final String ROLES = "roles";

	private JwtClaims() {
	}
}
