package com.eduflow.notification.monitor;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.message.MessageResolver;
import com.eduflow.contracts.EventTopics;
import com.eduflow.notification.NotificationMessageKey;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Dead Letter Topic browser of SCR10: what failed, why, and sending it back once the cause is fixed.
 *
 * <p>
 * A replay writes the same key and value to the original topic: the same key lands on the same partition, and the
 * consumers that failed process it again. Consumers that already processed it skip it by its {@code eventId}
 * ({@code processed_event}), so a replay only redoes the step that failed.
 */
@Service
public class DeadLetterService {

	private static final long SEND_TIMEOUT_SECONDS = 5;

	private final DeadLetterReader reader;
	private final EnvelopeSummary summary;
	private final JdbcTemplate jdbc;
	private final MessageResolver messages;
	private final Clock clock;
	private final KafkaTemplate<Object, Object> replayTemplate;

	public DeadLetterService(DeadLetterReader reader, EnvelopeSummary summary, JdbcTemplate jdbc,
			MessageResolver messages, Clock clock, ProducerFactory<Object, Object> producerFactory) {
		this.reader = reader;
		this.summary = summary;
		this.jdbc = jdbc;
		this.messages = messages;
		this.clock = clock;
		// Raw bytes in, raw bytes out: the replayed record is the failed one, not a re-serialized copy of it.
		// Not a bean: a second KafkaTemplate bean would stop Spring Boot from creating the default one.
		this.replayTemplate = new KafkaTemplate<>(producerFactory.copyWithConfigurationOverride(
				Map.of(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class,
						ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class)));
	}

	/** Newest first. */
	public List<DeadLetterResponse> list() {
		Map<String, Instant> replayed = new HashMap<>();
		jdbc.query("SELECT topic, partition_no, record_offset, replayed_at FROM dlt_replay",
				(RowCallbackHandler) row -> replayed.put(id(row.getString(1), row.getInt(2), row.getLong(3)),
						row.getTimestamp(4).toInstant()));
		return reader.latest().stream()
				.map(record -> toResponse(record,
						replayed.get(id(record.topic(), record.partition(), record.offset()))))
				.sorted(Comparator.comparing(DeadLetterResponse::timestamp).reversed())
				.toList();
	}

	/**
	 * The row is inserted first, inside the transaction: a second click (or a second admin) hits the primary key and
	 * gets "already replayed" instead of sending it twice. If the send fails, the transaction rolls back and the
	 * message can be replayed again.
	 *
	 * <p>
	 * Not the outbox pattern: the outbox stores envelopes, and this sends raw bytes. The remaining gap (sent, then the
	 * commit fails) only allows a second replay, which the idempotent consumers ignore.
	 */
	@Transactional
	public ReplayResponse replay(String topic, int partition, long offset, UUID adminId) {
		if (!MonitorTopics.deadLetterTopics().contains(topic)) {
			throw BusinessException.notFound(NotificationMessageKey.EVENT_MONITOR_DEAD_LETTER_NOT_FOUND);
		}
		ConsumerRecord<byte[], byte[]> record = reader.one(new TopicPartition(topic, partition), offset)
				.orElseThrow(() -> BusinessException.notFound(NotificationMessageKey.EVENT_MONITOR_DEAD_LETTER_NOT_FOUND));
		String original = originalTopic(record);

		int inserted = jdbc.update("""
				INSERT INTO dlt_replay (topic, partition_no, record_offset, replayed_at, replayed_by)
				VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
				""", topic, partition, offset, Timestamp.from(clock.instant()), adminId);
		if (inserted == 0) {
			throw BusinessException.conflict(NotificationMessageKey.EVENT_MONITOR_ALREADY_REPLAYED, original);
		}
		send(new ProducerRecord<>(original, record.key(), record.value()));

		NotificationMessageKey key = NotificationMessageKey.EVENT_MONITOR_REPLAYED;
		return new ReplayResponse(original, key.code(), messages.resolve(key, original));
	}

	private void send(ProducerRecord<Object, Object> record) {
		try {
			replayTemplate.send(record).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while replaying to " + record.topic(), ex);
		}
		catch (ExecutionException | TimeoutException ex) {
			throw new IllegalStateException("Could not replay to " + record.topic(), ex);
		}
	}

	private DeadLetterResponse toResponse(ConsumerRecord<byte[], byte[]> record, Instant replayedAt) {
		String value = text(record.value());
		EnvelopeSummary.Fields fields = summary.of(value);
		return new DeadLetterResponse(record.topic(), record.partition(), record.offset(), text(record.key()),
				originalTopic(record), header(record, KafkaHeaders.DLT_EXCEPTION_FQCN),
				header(record, KafkaHeaders.DLT_EXCEPTION_MESSAGE), Instant.ofEpochMilli(record.timestamp()),
				fields.type(), fields.eventId(), value, replayedAt);
	}

	/** The header Spring adds when it dead-letters a record; else the DLT name without its suffix. */
	private static String originalTopic(ConsumerRecord<byte[], byte[]> record) {
		String header = header(record, KafkaHeaders.DLT_ORIGINAL_TOPIC);
		if (header != null) {
			return header;
		}
		return record.topic().substring(0, record.topic().length() - EventTopics.DLT_SUFFIX.length());
	}

	private static String header(ConsumerRecord<byte[], byte[]> record, String name) {
		Header header = record.headers().lastHeader(name);
		return header == null ? null : text(header.value());
	}

	private static String text(byte[] bytes) {
		return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
	}

	private static String id(String topic, int partition, long offset) {
		return topic + "/" + partition + "/" + offset;
	}

	/**
	 * @param exceptionClass the class of the exception that sent it here
	 * @param timestamp when it was dead-lettered
	 * @param replayedAt when an admin sent it back, or {@code null}
	 */
	public record DeadLetterResponse(String topic, int partition, long offset, String key, String originalTopic,
			String exceptionClass, String exceptionMessage, Instant timestamp, String type, String eventId,
			String value, Instant replayedAt) {
	}

	public record ReplayResponse(String topic, String messageKey, String message) {
	}
}
