package com.eduflow.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The V0_1 migration and the guard against a real PostgreSQL. Needs Docker. */
@Testcontainers
class ProcessedEventGuardIntegrationTest {

	private static final String CONSUMER = "test-consumer";

	@Container
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	private static JdbcTemplate jdbc;
	private static TransactionTemplate transaction;
	private static ProcessedEventGuard guard;

	@BeforeAll
	static void migrate() {
		DataSource dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
				POSTGRES.getPassword());
		// Runs classpath:db/migration, i.e. the V0_1 migration shipped in eduflow-common
		Flyway.configure().dataSource(dataSource).load().migrate();

		jdbc = new JdbcTemplate(dataSource);
		jdbc.execute("CREATE TABLE seat_reservation (enrollment_id UUID PRIMARY KEY)");
		transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
		guard = new ProcessedEventGuard(jdbc, Clock.systemUTC());
	}

	@Test
	void theFirstDeliveryIsProcessedAndDuplicatesAreSkipped() {
		UUID eventId = UUID.randomUUID();

		assertThat(inTransaction(() -> guard.markProcessed(eventId, CONSUMER))).isTrue();
		assertThat(inTransaction(() -> guard.markProcessed(eventId, CONSUMER))).isFalse();
		assertThat(inTransaction(() -> guard.markProcessed(eventId, "another-consumer")))
				.as("each consumer handles the event once").isTrue();
	}

	@Test
	void aFailedBusinessChangeRollsBackTheMarkSoTheRetryProcessesTheEventAgain() {
		UUID eventId = UUID.randomUUID();
		UUID enrollmentId = UUID.randomUUID();

		assertThatIllegalStateException().isThrownBy(() -> transaction.executeWithoutResult(status -> {
			guard.markProcessed(eventId, CONSUMER);
			jdbc.update("INSERT INTO seat_reservation (enrollment_id) VALUES (?)", enrollmentId);
			throw new IllegalStateException("business failure");
		}));

		assertThat(seatsFor(enrollmentId)).isZero();
		assertThat(inTransaction(() -> guard.markProcessed(eventId, CONSUMER))).isTrue();
	}

	@Test
	void aDuplicateLeavesTheTransactionUsable() {
		UUID eventId = UUID.randomUUID();
		UUID enrollmentId = UUID.randomUUID();

		transaction.executeWithoutResult(status -> {
			assertThat(guard.markProcessed(eventId, CONSUMER)).isTrue();
			assertThat(guard.markProcessed(eventId, CONSUMER)).isFalse();
			jdbc.update("INSERT INTO seat_reservation (enrollment_id) VALUES (?)", enrollmentId);
		});

		assertThat(seatsFor(enrollmentId)).isOne();
	}

	/** Why the guard uses ON CONFLICT: a plain duplicate INSERT poisons the whole PostgreSQL transaction. */
	@Test
	void aPlainDuplicateInsertWouldAbortTheTransaction() {
		String plainInsert = "INSERT INTO processed_event (event_id, consumer, processed_at) VALUES (?, ?, now())";
		UUID eventId = UUID.randomUUID();

		transaction.executeWithoutResult(status -> {
			jdbc.update(plainInsert, eventId, CONSUMER);
			assertThatThrownBy(() -> jdbc.update(plainInsert, eventId, CONSUMER))
					.isInstanceOf(DuplicateKeyException.class);

			assertThatThrownBy(() -> jdbc.queryForObject("SELECT 1", Integer.class))
					.as("even after catching the error, the transaction is dead")
					.isInstanceOf(DataAccessException.class).hasMessageContaining("current transaction is aborted");
			status.setRollbackOnly();
		});
	}

	@Test
	void refusesToRunOutsideATransaction() {
		assertThatIllegalStateException().isThrownBy(() -> guard.markProcessed(UUID.randomUUID(), CONSUMER));
	}

	private static <T> T inTransaction(Supplier<T> work) {
		return transaction.execute(status -> work.get());
	}

	private static int seatsFor(UUID enrollmentId) {
		return jdbc.queryForObject("SELECT count(*) FROM seat_reservation WHERE enrollment_id = ?", Integer.class,
				enrollmentId);
	}
}
