package com.eduflow.enrollment;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.common.security.JwtClaims;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signs tokens the way user-service does, with the secret and issuer this service verifies, so tests can call the API
 * as an admin or a student without running user-service.
 */
public final class TestTokens {

	private final EduflowSecurityProperties security;

	public TestTokens(EduflowSecurityProperties security) {
		this.security = security;
	}

	/** {@code Authorization} header value for the seed admin. */
	public String admin() {
		return bearer(UUID.fromString("00000000-0000-7000-8000-000000000001"), "admin@eduflow.local", "ADMIN");
	}

	/** {@code Authorization} header value for a seed student. */
	public String student() {
		return bearer(UUID.fromString("00000000-0000-7000-8000-000000000011"), "student1@eduflow.local", "STUDENT");
	}

	/** {@code Authorization} header value for any student, e.g. one no other test uses. */
	public String student(UUID id) {
		return bearer(id, "student-" + id + "@eduflow.local", "STUDENT");
	}

	private String bearer(UUID userId, String email, String role) {
		var key = new SecretKeySpec(security.jwt().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		Instant now = Instant.now();
		var claims = JwtClaimsSet.builder()
				.issuer(security.jwt().issuer())
				.subject(userId.toString())
				.issuedAt(now)
				.expiresAt(now.plusSeconds(600))
				.claim(JwtClaims.EMAIL, email)
				.claim(JwtClaims.NAME, email)
				.claim(JwtClaims.ROLES, List.of(role))
				.build();
		String token = new NimbusJwtEncoder(new ImmutableSecret<>(key))
				.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
		return "Bearer " + token;
	}
}
