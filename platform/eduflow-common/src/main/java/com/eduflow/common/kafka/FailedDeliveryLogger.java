package com.eduflow.common.kafka;

import com.eduflow.contracts.EventTopics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.listener.RetryListener;

/**
 * Makes retries and dead letters visible in the log of the service: one WARN per failed attempt, one ERROR with the
 * stack trace when the record goes to its Dead Letter Topic. Spring itself only says "Record in retry", without the
 * reason, and nothing at all when a record is dead-lettered.
 *
 * <p>
 * The value is not logged: it may hold personal data, and the DLT keeps it anyway.
 */
class FailedDeliveryLogger implements RetryListener {

	private static final Logger log = LoggerFactory.getLogger(FailedDeliveryLogger.class);

	private final int maxAttempts;

	FailedDeliveryLogger(int maxAttempts) {
		this.maxAttempts = maxAttempts;
	}

	@Override
	public void failedDelivery(ConsumerRecord<?, ?> record, Exception ex, int deliveryAttempt) {
		log.warn("Attempt {}/{} failed for {}: {}", deliveryAttempt, maxAttempts, place(record),
				NestedExceptionUtils.getMostSpecificCause(ex).toString());
	}

	@Override
	public void recovered(ConsumerRecord<?, ?> record, Exception ex) {
		log.error("Gave up on {}, sent to {}", place(record), EventTopics.dlt(record.topic()), ex);
	}

	/** The record stays on its partition and is delivered again: nothing is lost, but the partition waits. */
	@Override
	public void recoveryFailed(ConsumerRecord<?, ?> record, Exception original, Exception failure) {
		log.error("Could not send {} to {}, it will be delivered again", place(record),
				EventTopics.dlt(record.topic()), failure);
	}

	private static String place(ConsumerRecord<?, ?> record) {
		return "%s-%d@%d (key %s)".formatted(record.topic(), record.partition(), record.offset(), record.key());
	}
}
