package com.eduflow.common.security;

import static java.util.Objects.requireNonNull;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Turns a JWT whose signature, issuer and expiry are already checked into an {@link AuthenticatedUserToken}. A token
 * with missing or malformed EduFlow claims is rejected with a 401, like a token with a bad signature.
 */
public class JwtUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	@Override
	public AbstractAuthenticationToken convert(Jwt jwt) {
		try {
			var user = new AuthenticatedUser(UUID.fromString(requireNonNull(jwt.getSubject(), "sub")),
					jwt.getClaimAsString(JwtClaims.EMAIL), jwt.getClaimAsString(JwtClaims.NAME), roles(jwt));
			return new AuthenticatedUserToken(user, jwt);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new InvalidBearerTokenException("The token does not carry valid EduFlow claims", e);
		}
	}

	private static Set<Role> roles(Jwt jwt) {
		List<String> names = requireNonNull(jwt.getClaimAsStringList(JwtClaims.ROLES), JwtClaims.ROLES);
		if (names.isEmpty()) {
			throw new IllegalArgumentException("A user has at least one role");
		}
		Set<Role> roles = EnumSet.noneOf(Role.class);
		names.forEach(name -> roles.add(Role.valueOf(name)));
		return roles;
	}
}
