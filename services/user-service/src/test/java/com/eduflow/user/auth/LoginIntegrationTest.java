package com.eduflow.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.AuthenticatedUser;
import com.eduflow.common.security.JwtUserConverter;
import com.eduflow.common.security.Role;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** {@code POST /api/auth/login} with the seed accounts (password {@code Passw0rd!}), against a real PostgreSQL. */
@DirtiesContext
@Testcontainers
@SpringBootTest(properties = "eduflow.kafka.topics.create=false")
class LoginIntegrationTest {

	private static final UUID STUDENT1_ID = UUID.fromString("00000000-0000-7000-8000-000000000011");

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private JwtDecoder jwtDecoder;

	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
	}

	@Test
	void aSeedStudentLogsInAndGetsATokenEveryServiceCanRead() throws Exception {
		String body = login("Student1@EduFlow.local", "Passw0rd!")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(Duration.ofHours(1).toSeconds()))
				.andExpect(jsonPath("$.user.id").value(STUDENT1_ID.toString()))
				.andExpect(jsonPath("$.user.role").value("STUDENT"))
				.andReturn().getResponse().getContentAsString();

		// Read the token back exactly like every other service does (eduflow-common)
		Jwt jwt = jwtDecoder.decode(JsonPath.read(body, "$.accessToken"));
		var principal = (AuthenticatedUser) new JwtUserConverter().convert(jwt).getPrincipal();
		assertThat(principal).isEqualTo(
				new AuthenticatedUser(STUDENT1_ID, "student1@eduflow.local", "An Nguyen", Set.of(Role.STUDENT)));
		assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(1));
	}

	@Test
	void theTokenGetsPastTheSecurityFilter() throws Exception {
		String token = JsonPath.read(login("admin@eduflow.local", "Passw0rd!").andReturn().getResponse()
				.getContentAsString(), "$.accessToken");

		// No endpoint is protected yet: 404 (instead of 401) shows the request was authenticated
		mvc.perform(get("/api/nothing-here")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/nothing-here").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound());
	}

	@Test
	void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() throws Exception {
		for (String[] credentials : new String[][] {{"student1@eduflow.local", "wrong-password"},
				{"nobody@eduflow.local", "Passw0rd!"}, {"student1@eduflow.local", "x".repeat(100)}}) {
			login(credentials[0], credentials[1])
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.messageKey").value("login.error.badCredentials"))
					.andExpect(jsonPath("$.message").value("Incorrect email or password."));
		}
	}

	@Test
	void missingFieldsAreValidationErrors() throws Exception {
		login("", "")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.validationFailed"))
				.andExpect(jsonPath("$.fieldErrors.length()").value(2));
	}

	private ResultActions login(String email, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)));
	}
}
