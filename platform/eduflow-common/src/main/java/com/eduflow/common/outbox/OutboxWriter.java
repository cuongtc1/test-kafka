package com.eduflow.common.outbox;

import com.eduflow.common.kafka.EventEnvelopeSerializer;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EventPayload;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The producer side of the Transactional Outbox: saves an event in the {@code outbox_event} table, in the transaction
 * that changes the business data. {@link OutboxRelay} sends it to Kafka afterwards.
 *
 * <pre>
 * &#64;Transactional
 * public Enrollment enroll(UUID courseId, UUID studentId) {
 *     var enrollment = enrollments.save(Enrollment.pending(courseId, studentId));
 *     outbox.add(new EnrollmentRequested(enrollment.getId(), courseId, studentId));
 *     return enrollment;
 * }
 * </pre>
 *
 * <p>
 * Both rows commit together or not at all, so the database and Kafka can no longer disagree: no event for a change
 * that was rolled back, and no change whose event is lost because Kafka was down at that moment. The event reaches
 * Kafka a little later (the relay's poll interval) and possibly more than once, never zero times.
 *
 * <p>
 * Native SQL through {@link JdbcTemplate}: Spring's JPA transaction manager shares its JDBC connection with it, so the
 * insert belongs to the same transaction as the entities saved by Hibernate.
 */
public class OutboxWriter {

	private static final String INSERT = """
			INSERT INTO outbox_event (event_id, event_type, topic, message_key, envelope, created_at)
			VALUES (?, ?, ?, ?, ?::jsonb, ?)
			""";

	private final JdbcTemplate jdbcTemplate;
	private final Clock clock;
	private final EventEnvelopeSerializer serializer = new EventEnvelopeSerializer();

	public OutboxWriter(JdbcTemplate jdbcTemplate, Clock clock) {
		this.jdbcTemplate = jdbcTemplate;
		this.clock = clock;
	}

	/**
	 * Wraps the payload in a new envelope and saves it for publishing.
	 *
	 * @return the saved envelope (its {@code eventId} is the one consumers will see)
	 * @throws IllegalStateException
	 *             when called outside a transaction: the event would then be saved even if the business change fails
	 */
	public <T extends EventPayload> EventEnvelope<T> add(T payload) {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			throw new IllegalStateException(
					"OutboxWriter.add must run in the same transaction as the business change (use @Transactional)");
		}
		EventEnvelope<T> envelope = EventEnvelope.of(payload);
		String json = new String(serializer.serialize(envelope.topic(), envelope), StandardCharsets.UTF_8);
		jdbcTemplate.update(INSERT, envelope.eventId(), envelope.type(), envelope.topic(), envelope.key(), json,
				OffsetDateTime.now(clock));
		return envelope;
	}
}
