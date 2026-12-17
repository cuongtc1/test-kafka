package com.eduflow.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Starts the whole service against real PostgreSQL, Kafka and Mailpit. The context only starts if Flyway's schema
 * matches the entities ({@code ddl-auto: validate}), so a successful start is itself the first check.
 */
@IntegrationTest
class NotificationServiceApplicationTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void flywayRunsTheSharedMigrationsTheSchemaThenTheDevCopiesOfTheSeeds() {
		List<String> versions = jdbc.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class);

		assertThat(versions).containsExactly("0.1", "0.2", "1", "1.1", "2", "3");
		assertThat(jdbc.queryForObject("SELECT full_name FROM user_contact WHERE email = 'student1@eduflow.local'",
				String.class)).isEqualTo("An Nguyen");
		assertThat(jdbc.queryForObject("SELECT title FROM course_info WHERE course_id = ?::uuid", String.class,
				"00000000-0000-7000-8000-000000000203")).isEqualTo("Apache Kafka for Developers");
	}
}
