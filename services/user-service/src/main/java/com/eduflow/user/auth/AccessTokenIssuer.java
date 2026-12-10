package com.eduflow.user.auth;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.common.security.JwtClaims;
import com.eduflow.user.account.UserAccount;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Writes the access token with the claims {@link JwtClaims} defines, so that the {@code JwtUserConverter} of every
 * service can read it back into an {@code AuthenticatedUser}.
 */
@Component
public class AccessTokenIssuer {

	private final JwtEncoder encoder;
	private final String issuer;
	private final Duration ttl;
	private final Clock clock;

	public AccessTokenIssuer(JwtEncoder encoder, EduflowSecurityProperties security,
			TokenConfiguration.TokenProperties token, Clock clock) {
		this.encoder = encoder;
		this.issuer = security.jwt().issuer();
		this.ttl = token.ttl();
		this.clock = clock;
	}

	public AccessToken issue(UserAccount account) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(issuer)
				.subject(account.getId().toString())
				.issuedAt(now)
				.expiresAt(now.plus(ttl))
				.claim(JwtClaims.EMAIL, account.getEmail())
				.claim(JwtClaims.NAME, account.getFullName())
				.claim(JwtClaims.ROLES, List.of(account.getRole().name()))
				.build();
		String value = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
		return new AccessToken(value, ttl);
	}

	/** A signed token and how long it stays valid. */
	public record AccessToken(String value, Duration ttl) {
	}
}
