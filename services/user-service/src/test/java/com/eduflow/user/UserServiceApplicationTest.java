package com.eduflow.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.security.Role;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts the whole service against a real PostgreSQL. The context only starts if Flyway's schema matches the
 * entities ({@code ddl-auto: validate}), so a successful start is itself the first check.
 */
@DirtiesContext
@Testcontainers
@SpringBootTest(properties = "eduflow.kafka.topics.create=false")
class UserServiceApplicationTest {

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	@Autowired
	private UserAccountRepository repository;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void flywayRunsTheSharedMigrationThenTheSchemaThenTheSeed() {
		List<String> versions = jdbc.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class);

		assertThat(versions).containsExactly("0.1", "1", "1.1");
	}

	@Test
	void theSeedHasOneAdminAndThreeStudentsWithTheDevPassword() {
		List<UserAccount> users = repository.findAll();

		assertThat(users).extracting(UserAccount::getRole)
				.containsExactlyInAnyOrder(Role.ADMIN, Role.STUDENT, Role.STUDENT, Role.STUDENT);
		var encoder = new BCryptPasswordEncoder();
		assertThat(users).allMatch(user -> encoder.matches("Passw0rd!", user.getPasswordHash()));
	}

	@Test
	@Transactional // rolled back after the test, so the seed test still sees only the seed rows
	void savingANewUserGeneratesATimeOrderedId() {
		var saved = repository.saveAndFlush(
				new UserAccount("  New.Student@Example.COM ", "New Student", "hash", Role.STUDENT, Instant.now()));

		assertThat(saved.getId()).isNotNull();
		assertThat(saved.getId().version()).as("UUID version 7").isEqualTo(7);
		assertThat(repository.findById(saved.getId())).get()
				.extracting(UserAccount::getEmail)
				.isEqualTo("new.student@example.com");
	}
}
