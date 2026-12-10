package com.eduflow.user.event;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.UserRegistered;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends user events to Kafka once the database transaction that produced them has committed.
 *
 * <p>
 * Writing to the database and to Kafka cannot happen atomically (the "dual write" problem). Publishing after the
 * commit picks the lesser evil:
 * <ul>
 * <li>never a ghost event: a rolled-back sign-up publishes nothing;</li>
 * <li>but an event can be lost: if Kafka is down, or the service dies right after the commit, the user exists and no
 * {@code UserRegistered} is ever sent (no welcome email). The failure is logged with the event id.</li>
 * </ul>
 * The Transactional Outbox (plan step 5.1) closes that gap: the event is stored in the same transaction as the user
 * and sent afterwards, retried until Kafka accepts it.
 */
@Component
public class UserEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

	private final KafkaTemplate<String, EventEnvelope<?>> kafka;

	public UserEventPublisher(KafkaTemplate<String, EventEnvelope<?>> kafka) {
		this.kafka = kafka;
	}

	/**
	 * Runs after the commit, on the thread that committed. The user is already saved, so nothing thrown here may reach
	 * the caller: the sign-up succeeded and must be answered with 201.
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onUserRegistered(UserRegistered payload) {
		send(EventEnvelope.of(payload));
	}

	private void send(EventEnvelope<?> event) {
		try {
			// Asynchronous: the record is batched and sent in the background; the callback runs when the broker answers
			kafka.send(event.topic(), event.key(), event).whenComplete((result, failure) -> {
				if (failure != null) {
					logLost(event, failure);
				}
				else {
					var metadata = result.getRecordMetadata();
					log.info("Published {} {} with key {} to {}-{} at offset {}", event.type(), event.eventId(),
							event.key(), metadata.topic(), metadata.partition(), metadata.offset());
				}
			});
		}
		catch (RuntimeException failure) {
			// send() itself throws when it cannot even queue the record (e.g. no broker within max.block.ms)
			logLost(event, failure);
		}
	}

	private static void logLost(EventEnvelope<?> event, Throwable failure) {
		log.error("LOST event {} {} with key {}: it was not published (fixed by the outbox in step 5.1)",
				event.type(), event.eventId(), event.key(), failure);
	}
}
