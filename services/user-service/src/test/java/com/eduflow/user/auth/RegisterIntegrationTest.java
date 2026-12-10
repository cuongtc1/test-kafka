package com.eduflow.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.Role;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** {@code POST /api/auth/register} through the real security chain, against a real PostgreSQL. */
@DirtiesContext
@Testcontainers
@SpringBootTest(properties = "eduflow.kafka.topics.create=false")
class RegisterIntegrationTest {

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private UserAccountRepository accounts;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
	}

	@Test
	void aNewStudentCanSignUpWithoutAToken() throws Exception {
		String body = register("""
				{"fullName": " Dung Pham ", "email": "Dung.Pham@Example.com", "password": "Secret123"}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("dung.pham@example.com"))
				.andExpect(jsonPath("$.fullName").value("Dung Pham"))
				.andExpect(jsonPath("$.messageKey").value("register.success.created"))
				.andExpect(jsonPath("$.message").value("Your account has been created. You can log in now."))
				.andReturn().getResponse().getContentAsString();

		UserAccount stored = accounts.findById(UUID.fromString(JsonPath.read(body, "$.id"))).orElseThrow();
		assertThat(stored.getRole()).isEqualTo(Role.STUDENT);
		assertThat(stored.getPasswordHash()).isNotEqualTo("Secret123");
		assertThat(passwordEncoder.matches("Secret123", stored.getPasswordHash())).isTrue();
	}

	@Test
	void aTakenEmailIsRejectedWhateverItsCase() throws Exception {
		register("""
				{"fullName": "Someone Else", "email": "Student1@EduFlow.local", "password": "Secret123"}""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.messageKey").value("register.error.emailTaken"))
				.andExpect(jsonPath("$.message").value("The email student1@eduflow.local is already in use."));
	}

	@Test
	void eachInvalidFieldIsReported() throws Exception {
		register("""
				{"fullName": "", "email": "not-an-email", "password": "short"}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.validationFailed"))
				.andExpect(jsonPath("$.fieldErrors.length()").value(3))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')].messageKey")
						.value("register.validation.passwordTooShort"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')].message")
						.value("Must be at least 8 characters."))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'email')].messageKey")
						.value("common.validation.invalidEmail"));
	}

	/** Layer 2 relies on Hibernate reading the constraint name out of the real PostgreSQL error. */
	@Test
	void theUniqueConstraintIsRecognisedByName() {
		var duplicate = new UserAccount("admin@eduflow.local", "Copy Cat", "hash", Role.STUDENT, Instant.now());

		var error = catchThrowableOfType(DataIntegrityViolationException.class,
				() -> accounts.saveAndFlush(duplicate));

		assertThat(RegistrationService.violates(error, UserAccount.EMAIL_UNIQUE_CONSTRAINT)).isTrue();
	}

	private ResultActions register(String json) throws Exception {
		return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json));
	}
}
