package com.eduflow.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

/** The whole filter chain with real HS256 tokens, signed here the way user-service will sign them. */
@SpringBootTest(properties = {"eduflow.security.jwt.secret=" + SecurityIntegrationTest.SECRET,
		"eduflow.security.public-paths=/test/public/**", "spring.messages.basename=messages-common",
		"eduflow.kafka.topics.create=false"})
class SecurityIntegrationTest {

	static final String SECRET = "test-only-secret-at-least-32-characters-long";
	private static final UUID USER_ID = UUID.randomUUID();

	@Autowired
	private WebApplicationContext context;

	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(SecurityMockMvcConfigurers.springSecurity()).build();
	}

	@Test
	void aRequestWithoutTokenIsUnauthorized() throws Exception {
		mvc.perform(get("/test/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
				.andExpect(jsonPath("$.messageKey").value("common.error.unauthorized"))
				.andExpect(jsonPath("$.message").value("Please log in to continue."))
				.andExpect(jsonPath("$.path").value("/test/me"));
	}

	@Test
	void invalidTokensAreUnauthorized() throws Exception {
		Instant now = Instant.now();
		expectUnauthorized(token(SECRET.replace('t', 'x'), "eduflow", now, List.of("STUDENT")));
		expectUnauthorized(token(SECRET, "eduflow", now.minusSeconds(7200), List.of("STUDENT")));
		expectUnauthorized(token(SECRET, "someone-else", now, List.of("STUDENT")));
		expectUnauthorized(token(SECRET, "eduflow", now, List.of("SUPERUSER")));
		expectUnauthorized("not.a.jwt");
	}

	@Test
	void aValidTokenGivesTheControllerTheCurrentUser() throws Exception {
		mvc.perform(get("/test/me").header(HttpHeaders.AUTHORIZATION, bearer(List.of("STUDENT"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(USER_ID.toString()))
				.andExpect(jsonPath("$.email").value("an@example.com"))
				.andExpect(jsonPath("$.admin").value(false));
	}

	@Test
	void aRoleCheckFailureIsForbidden() throws Exception {
		mvc.perform(get("/test/admin").header(HttpHeaders.AUTHORIZATION, bearer(List.of("STUDENT"))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.messageKey").value("common.error.forbidden"));
		mvc.perform(get("/test/admin").header(HttpHeaders.AUTHORIZATION, bearer(List.of("ADMIN"))))
				.andExpect(status().isOk());
	}

	@Test
	void publicPathsNeedNoToken() throws Exception {
		mvc.perform(get("/test/public/ping")).andExpect(status().isOk());
	}

	private void expectUnauthorized(String token) throws Exception {
		mvc.perform(get("/test/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.messageKey").value("common.error.unauthorized"));
	}

	private static String bearer(List<String> roles) {
		return "Bearer " + token(SECRET, "eduflow", Instant.now(), roles);
	}

	private static String token(String secret, String issuer, Instant issuedAt, List<String> roles) {
		var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		var claims = JwtClaimsSet.builder()
				.issuer(issuer)
				.subject(USER_ID.toString())
				.claim(JwtClaims.EMAIL, "an@example.com")
				.claim(JwtClaims.NAME, "An Nguyen")
				.claim(JwtClaims.ROLES, roles)
				.issuedAt(issuedAt)
				.expiresAt(issuedAt.plusSeconds(3600))
				.build();
		return new NimbusJwtEncoder(new ImmutableSecret<>(key))
				.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
	}

	@SpringBootConfiguration
	@EnableAutoConfiguration
	@Import(TestController.class)
	static class TestApp {
	}

	@RestController
	static class TestController {

		@GetMapping("/test/me")
		Map<String, Object> me(@CurrentUser AuthenticatedUser user) {
			return Map.of("id", user.id(), "email", user.email(), "admin", user.hasRole(Role.ADMIN));
		}

		@GetMapping("/test/admin")
		@PreAuthorize("hasRole('ADMIN')")
		String admin() {
			return "ok";
		}

		@GetMapping("/test/public/ping")
		String ping() {
			return "pong";
		}
	}
}
