package com.eduflow.notification.monitor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads Dead Letter Topics on demand, with a short-lived consumer that belongs to no group.
 *
 * <p>
 * Without a group, the consumer picks its partitions itself ({@code assign}, not {@code subscribe}), jumps to any offset
 * ({@code seek}) and commits nothing: browsing a DLT changes no offset and adds no line to the consumer lag table. Keys
 * and values stay raw bytes, so a poison message is read exactly as it was written.
 */
@Component
class DeadLetterReader {

	/** Each DLT partition shows its newest records only; older ones stay in Kafka until the retention removes them. */
	static final int LATEST_PER_PARTITION = 50;

	private static final Duration DEADLINE = Duration.ofSeconds(5);
	private static final Duration POLL = Duration.ofMillis(200);

	private final Map<String, Object> config;

	DeadLetterReader(ConsumerFactory<?, ?> consumers) {
		Map<String, Object> settings = new HashMap<>(consumers.getConfigurationProperties());
		settings.remove(ConsumerConfig.GROUP_ID_CONFIG);
		settings.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
		settings.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
		settings.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
		this.config = Map.copyOf(settings);
	}

	/** The newest records of every DLT partition. */
	List<ConsumerRecord<byte[], byte[]>> latest() {
		try (var consumer = new KafkaConsumer<byte[], byte[]>(config)) {
			List<TopicPartition> partitions = new ArrayList<>();
			for (String topic : MonitorTopics.deadLetterTopics()) {
				consumer.partitionsFor(topic, DEADLINE)
						.forEach(info -> partitions.add(new TopicPartition(topic, info.partition())));
			}
			consumer.assign(partitions);
			Map<TopicPartition, Long> begin = consumer.beginningOffsets(partitions, DEADLINE);
			Map<TopicPartition, Long> end = consumer.endOffsets(partitions, DEADLINE);
			partitions.forEach(partition -> consumer.seek(partition,
					Math.max(begin.get(partition), end.get(partition) - LATEST_PER_PARTITION)));
			return readUntil(consumer, end);
		}
	}

	/** One record, if that offset still exists on the partition. */
	Optional<ConsumerRecord<byte[], byte[]>> one(TopicPartition partition, long offset) {
		try (var consumer = new KafkaConsumer<byte[], byte[]>(config)) {
			consumer.assign(List.of(partition));
			long begin = consumer.beginningOffsets(List.of(partition), DEADLINE).get(partition);
			long end = consumer.endOffsets(List.of(partition), DEADLINE).get(partition);
			if (offset < begin || offset >= end) {
				return Optional.empty();
			}
			consumer.seek(partition, offset);
			return readUntil(consumer, Map.of(partition, offset + 1)).stream()
					.filter(record -> record.offset() == offset)
					.findFirst();
		}
	}

	/** Polls until each partition reached its end offset (taken before reading: records written meanwhile wait). */
	private static List<ConsumerRecord<byte[], byte[]>> readUntil(KafkaConsumer<byte[], byte[]> consumer,
			Map<TopicPartition, Long> end) {
		List<ConsumerRecord<byte[], byte[]>> records = new ArrayList<>();
		long deadline = System.nanoTime() + DEADLINE.toNanos();
		while (end.entrySet().stream().anyMatch(entry -> consumer.position(entry.getKey()) < entry.getValue())) {
			if (System.nanoTime() > deadline) {
				throw new IllegalStateException("Reading the Dead Letter Topics took longer than " + DEADLINE);
			}
			for (ConsumerRecord<byte[], byte[]> record : consumer.poll(POLL)) {
				TopicPartition partition = new TopicPartition(record.topic(), record.partition());
				if (record.offset() < end.get(partition)) {
					records.add(record);
				}
			}
		}
		return records;
	}
}
