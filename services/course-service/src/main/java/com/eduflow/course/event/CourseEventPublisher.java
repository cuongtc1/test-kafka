package com.eduflow.course.event;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.CourseUpdated;
import com.eduflow.contracts.event.EventPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends course events to {@code eduflow.course.events} once the transaction that changed the course has committed.
 *
 * <p>
 * Same approach, and same weakness, as user-service's {@code UserEventPublisher}: a rolled-back change publishes
 * nothing, but if Kafka is down after the commit the event is lost (logged as {@code LOST event}). The Transactional
 * Outbox (plan step 5.1) replaces this class; until then it is a deliberate copy rather than shared code.
 *
 * <p>
 * The key is the course id: every event of one course goes to the same partition, so a consumer always sees
 * {@code CoursePublished} before the {@code CourseUpdated} that follows it.
 */
@Component
public class CourseEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(CourseEventPublisher.class);

	private final KafkaTemplate<String, EventEnvelope<?>> kafka;

	public CourseEventPublisher(KafkaTemplate<String, EventEnvelope<?>> kafka) {
		this.kafka = kafka;
	}

	/** Runs on the committing thread. The change is already saved: nothing thrown here may reach the admin. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,
			classes = { CoursePublished.class, CourseUpdated.class })
	public void onCourseEvent(EventPayload payload) {
		var event = EventEnvelope.of(payload);
		try {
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
			logLost(event, failure); // the record could not even be queued (no broker within max.block.ms)
		}
	}

	private static void logLost(EventEnvelope<?> event, Throwable failure) {
		log.error("LOST event {} {} with key {}: it was not published (fixed by the outbox in step 5.1)",
				event.type(), event.eventId(), event.key(), failure);
	}
}
