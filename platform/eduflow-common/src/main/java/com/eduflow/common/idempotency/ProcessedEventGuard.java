package com.eduflow.common.idempotency;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Makes a Kafka consumer idempotent (AGENTS.md Rule 5). Kafka guarantees "at least once": after a crash or a
 * rebalance, the same event can be delivered again, and must not, for example, reserve a second seat.
 *
 * <pre>
 * &#64;KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
 * &#64;Transactional
 * void on(EventEnvelope&lt;?&gt; event) {
 *     if (!guard.markProcessed(event.eventId(), "course-seat-reservation")) {
 *         return; // already handled: skip
 *     }
 *     // business change...
 * }
 * </pre>
 *
 * <p>
 * The mark and the business change share one database transaction: if the business change fails, the mark is rolled
 * back too and the retry processes the event again; if it commits, both are saved together.
 *
 * <p>
 * Why native SQL and not a JPA {@code persist()}: inserting a duplicate primary key makes PostgreSQL abort the whole
 * transaction, so catching the exception would not let the listener continue. {@code ON CONFLICT DO NOTHING} turns the
 * duplicate into "0 rows inserted", with no error.
 */
public class ProcessedEventGuard {

	private static final String INSERT = """
			INSERT INTO processed_event (event_id, consumer, processed_at)
			VALUES (?, ?, ?)
			ON CONFLICT DO NOTHING
			""";

	private final JdbcTemplate jdbcTemplate;
	private final Clock clock;

	public ProcessedEventGuard(JdbcTemplate jdbcTemplate, Clock clock) {
		this.jdbcTemplate = jdbcTemplate;
		this.clock = clock;
	}

	/**
	 * Records that {@code consumer} handled {@code eventId}.
	 *
	 * @param consumer
	 *            a stable name for the listener, so two listeners of one service can each handle the same event
	 * @return {@code true} the first time (process the event), {@code false} for a duplicate (skip it)
	 * @throws IllegalStateException
	 *             when called outside a transaction: the mark would then be saved even if the business change fails
	 */
	public boolean markProcessed(UUID eventId, String consumer) {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			throw new IllegalStateException(
					"markProcessed must run in the same transaction as the business change (use @Transactional)");
		}
		return jdbcTemplate.update(INSERT, eventId, consumer, OffsetDateTime.now(clock)) == 1;
	}
}
