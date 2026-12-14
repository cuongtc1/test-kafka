package com.eduflow.common.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The publishing side of the Transactional Outbox: a background thread that sends the rows saved by
 * {@link OutboxWriter} to Kafka, oldest first, and marks each one as published once Kafka has acknowledged it.
 *
 * <p>
 * <b>At least once.</b> If the service dies after Kafka acknowledged a message but before {@code published_at} is
 * committed, the row is sent again on restart. The duplicate has the same {@code eventId}, so idempotent consumers
 * (AGENTS.md Rule 5) skip it. The opposite, an event that is never sent, cannot happen.
 *
 * <p>
 * <b>Order.</b> Rows go out one by one, by id, and the batch stops at the first failure, so a later event of the same
 * entity never overtakes an earlier one. With several instances of a service, a PostgreSQL advisory lock lets only one
 * relay work at a time: two relays sending in parallel could reorder events.
 */
public class OutboxRelay implements SmartLifecycle {

	/** Any constant: advisory locks are per database, and each service has its own database. */
	static final long LOCK_ID = 0x0ED0F10L;

	private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

	private static final String SELECT_PENDING = """
			SELECT id, event_id, event_type, topic, message_key, envelope::text AS envelope
			FROM outbox_event WHERE published_at IS NULL ORDER BY id LIMIT ?
			""";

	private final JdbcTemplate jdbcTemplate;
	private final TransactionTemplate transactionTemplate;
	private final KafkaOperations<String, String> kafka;
	private final EduflowOutboxProperties properties;
	private final Clock clock;
	private ScheduledExecutorService scheduler;

	public OutboxRelay(JdbcTemplate jdbcTemplate, TransactionTemplate transactionTemplate,
			KafkaOperations<String, String> kafka, EduflowOutboxProperties properties, Clock clock) {
		this.jdbcTemplate = jdbcTemplate;
		this.transactionTemplate = transactionTemplate;
		this.kafka = kafka;
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * Sends up to {@code batch-size} pending rows, in one transaction. Public so tests can drive it without waiting.
	 *
	 * @return how many rows were published; 0 when another instance holds the lock or a send failed first
	 */
	public int relayPending() {
		Integer published = transactionTemplate.execute(status -> {
			// Released automatically at the end of this transaction
			if (!Boolean.TRUE.equals(
					jdbcTemplate.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, LOCK_ID))) {
				return 0;
			}
			int sent = 0;
			for (PendingEvent event : jdbcTemplate.query(SELECT_PENDING, PendingEvent.MAPPER,
					properties.batchSize())) {
				if (!send(event)) {
					break; // keep the order: retry this row before any later one
				}
				jdbcTemplate.update("UPDATE outbox_event SET published_at = ?, attempts = attempts + 1 WHERE id = ?",
						OffsetDateTime.now(clock), event.id());
				sent++;
			}
			return sent;
		});
		return published == null ? 0 : published;
	}

	/** Deletes published rows older than the retention period. Pending rows are never deleted. */
	public int deletePublished() {
		return jdbcTemplate.update("DELETE FROM outbox_event WHERE published_at < ?",
				OffsetDateTime.now(clock).minus(properties.retention()));
	}

	private boolean send(PendingEvent event) {
		try {
			var result = kafka.send(event.topic(), event.key(), event.envelope()).get(
					properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
			var metadata = result.getRecordMetadata();
			log.info("Published {} {} with key {} to {}-{} at offset {}", event.type(), event.eventId(), event.key(),
					metadata.topic(), metadata.partition(), metadata.offset());
			return true;
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false; // shutting down: the row stays pending and is sent after the restart
		}
		catch (ExecutionException | TimeoutException | RuntimeException e) {
			Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
			String error = String.valueOf(cause);
			jdbcTemplate.update("UPDATE outbox_event SET attempts = attempts + 1, last_error = ? WHERE id = ?",
					error.substring(0, Math.min(error.length(), 1000)), event.id());
			log.warn("Could not publish {} {} with key {} yet, will retry: {}", event.type(), event.eventId(),
					event.key(), error);
			return false;
		}
	}

	/** One scheduled run: keep sending while full batches come back, then wait for the next poll. */
	private void poll() {
		try {
			while (relayPending() == properties.batchSize()) {
				// more rows may be waiting
			}
		}
		catch (RuntimeException e) {
			log.error("Outbox relay run failed, will retry", e); // e.g. the database is down; never stop the thread
		}
	}

	private void cleanUp() {
		try {
			int deleted = deletePublished();
			if (deleted > 0) {
				log.info("Deleted {} published outbox rows older than {}", deleted, properties.retention());
			}
		}
		catch (RuntimeException e) {
			log.error("Outbox clean-up failed, will retry", e);
		}
	}

	@Override
	public synchronized void start() {
		scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("outbox-relay").daemon()
				.factory());
		scheduler.scheduleWithFixedDelay(this::poll, 0, properties.pollInterval().toMillis(), TimeUnit.MILLISECONDS);
		long cleanup = properties.cleanupInterval().toMillis();
		scheduler.scheduleWithFixedDelay(this::cleanUp, cleanup, cleanup, TimeUnit.MILLISECONDS);
	}

	/** Runs before the Kafka producer and the database pool close (highest phase stops first). */
	@Override
	public synchronized void stop() {
		scheduler.shutdownNow();
		try {
			scheduler.awaitTermination(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		scheduler = null;
	}

	@Override
	public synchronized boolean isRunning() {
		return scheduler != null;
	}

	private record PendingEvent(long id, UUID eventId, String type, String topic, String key, String envelope) {

		static final RowMapper<PendingEvent> MAPPER = (rs, row) -> new PendingEvent(rs.getLong("id"),
				rs.getObject("event_id", UUID.class), rs.getString("event_type"), rs.getString("topic"),
				rs.getString("message_key"), rs.getString("envelope"));
	}
}
