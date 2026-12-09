package com.eduflow.common.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/** What Spring Security stores for a request with a valid JWT: the user as principal, the token as credentials. */
public class AuthenticatedUserToken extends AbstractAuthenticationToken {

	private final AuthenticatedUser user;
	private final Jwt jwt;

	public AuthenticatedUserToken(AuthenticatedUser user, Jwt jwt) {
		super(user.roles().stream().map(role -> new SimpleGrantedAuthority(role.authority())).toList());
		this.user = user;
		this.jwt = jwt;
		setAuthenticated(true);
	}

	@Override
	public AuthenticatedUser getPrincipal() {
		return user;
	}

	@Override
	public Jwt getCredentials() {
		return jwt;
	}

	@Override
	public String getName() {
		return user.id().toString();
	}
}
