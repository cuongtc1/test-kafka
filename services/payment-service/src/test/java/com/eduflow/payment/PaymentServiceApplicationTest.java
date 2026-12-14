package com.eduflow.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Starts the whole service against a real PostgreSQL. The context only starts if Flyway's schema matches the
 * entities ({@code ddl-auto: validate}), so a successful start is itself the first check.
 */
@IntegrationTest
class PaymentServiceApplicationTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void flywayRunsTheSharedMigrationsThenTheSchemaWithItsSettingRow() {
		List<String> versions = jdbc.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class);

		assertThat(versions).containsExactly("0.1", "0.2", "1");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_setting", Integer.class)).isOne();
	}
}
