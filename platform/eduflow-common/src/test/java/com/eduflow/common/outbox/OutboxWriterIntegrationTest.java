package com.eduflow.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentRequested;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The V0_2 migration and the writer against a real PostgreSQL. Needs Docker. */
@Testcontainers
class OutboxWriterIntegrationTest {

	@Container
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	private static JdbcTemplate jdbc;
	private static TransactionTemplate transaction;
	private static OutboxWriter writer;

	@BeforeAll
	static void setUp() {
		DataSource dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
				POSTGRES.getPassword());
		Flyway.configure().dataSource(dataSource).load().migrate(); // V0_1 and V0_2 from eduflow-common
		jdbc = new JdbcTemplate(dataSource);
		jdbc.execute("CREATE TABLE enrollment (id UUID PRIMARY KEY)");
		transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
		writer = new OutboxWriter(jdbc, Clock.systemUTC());
	}

	@Test
	void theEventIsSavedWithTheBusinessChange() {
		UUID enrollmentId = UUID.randomUUID();

		var envelope = transaction.execute(status -> {
			jdbc.update("INSERT INTO enrollment (id) VALUES (?)", enrollmentId);
			return writer.add(new EnrollmentRequested(enrollmentId, UUID.randomUUID(), UUID.randomUUID()));
		});

		Map<String, Object> row = jdbc.queryForMap("""
				SELECT event_type, topic, message_key, envelope ->> 'eventId' AS envelope_event_id,
					envelope -> 'payload' ->> 'enrollmentId' AS payload_enrollment_id, published_at, attempts
				FROM outbox_event WHERE event_id = ?
				""", envelope.eventId());
		assertThat(row).containsEntry("event_type", "EnrollmentRequested")
				.containsEntry("topic", EventTopics.ENROLLMENT_EVENTS)
				.containsEntry("message_key", enrollmentId.toString())
				.containsEntry("envelope_event_id", envelope.eventId().toString())
				.containsEntry("payload_enrollment_id", enrollmentId.toString()).containsEntry("published_at", null)
				.containsEntry("attempts", 0);
	}

	@Test
	void aRolledBackChangeLeavesNoEventBehind() {
		UUID enrollmentId = UUID.randomUUID();

		assertThatIllegalStateException().isThrownBy(() -> transaction.executeWithoutResult(status -> {
			jdbc.update("INSERT INTO enrollment (id) VALUES (?)", enrollmentId);
			writer.add(new EnrollmentRequested(enrollmentId, UUID.randomUUID(), UUID.randomUUID()));
			throw new IllegalStateException("business failure");
		}));

		assertThat(count("SELECT count(*) FROM enrollment WHERE id = ?", enrollmentId)).isZero();
		assertThat(count("SELECT count(*) FROM outbox_event WHERE message_key = ?", enrollmentId.toString()))
				.isZero();
	}

	@Test
	void refusesToWriteOutsideATransaction() {
		assertThatIllegalStateException().isThrownBy(
				() -> writer.add(new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())));
	}

	private static int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}
}
