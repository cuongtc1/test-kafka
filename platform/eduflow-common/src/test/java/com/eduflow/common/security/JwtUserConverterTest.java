package com.eduflow.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

class JwtUserConverterTest {

	private static final UUID USER_ID = UUID.randomUUID();

	private final JwtUserConverter converter = new JwtUserConverter();

	@Test
	void buildsTheUserAndItsAuthorities() {
		var token = converter.convert(jwt(claims -> {
		}));

		assertThat(token.getPrincipal()).isEqualTo(
				new AuthenticatedUser(USER_ID, "an@example.com", "An Nguyen", Set.of(Role.STUDENT)));
		assertThat(token.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_STUDENT");
		assertThat(token.getName()).isEqualTo(USER_ID.toString());
		assertThat(token.isAuthenticated()).isTrue();
	}

	@Test
	void rejectsTokensWithoutValidClaims() {
		assertRejected(builder -> builder.subject("not-a-uuid"));
		assertRejected(builder -> builder.claims(claims -> claims.remove(JwtClaims.EMAIL)));
		assertRejected(builder -> builder.claims(claims -> claims.remove(JwtClaims.ROLES)));
		assertRejected(builder -> builder.claim(JwtClaims.ROLES, List.of()));
		assertRejected(builder -> builder.claim(JwtClaims.ROLES, List.of("SUPERUSER")));
	}

	private void assertRejected(Consumer<Jwt.Builder> change) {
		assertThatThrownBy(() -> converter.convert(jwt(change))).isInstanceOf(InvalidBearerTokenException.class);
	}

	private static Jwt jwt(Consumer<Jwt.Builder> change) {
		Jwt.Builder builder = Jwt.withTokenValue("token")
				.header("alg", "HS256")
				.subject(USER_ID.toString())
				.claim(JwtClaims.EMAIL, "an@example.com")
				.claim(JwtClaims.NAME, "An Nguyen")
				.claim(JwtClaims.ROLES, List.of("STUDENT"))
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600));
		change.accept(builder);
		return builder.build();
	}
}
