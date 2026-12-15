package com.eduflow.course.reservation;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.PaymentFailed;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.payment.events} in the {@code course-service} group and releases the seat of each failed
 * payment.
 *
 * <p>
 * The records are keyed by enrollment id, not course id, so two releases of one course can run on two threads at once;
 * the course {@code @Version} keeps the seat count right ({@link VersionRaceRetry}).
 *
 * <p>
 * DB commit vs offset commit: the release transaction commits when {@link SeatReleaseService#release} returns; the
 * container commits the Kafka offset only after this method returns. A crash between the two redelivers the record,
 * and the {@code processed_event} row, saved in that same transaction, makes the second delivery a no-op.
 */
@Component
public class PaymentFailedListener {

	private final SeatReleaseService releases;

	public PaymentFailedListener(SeatReleaseService releases) {
		this.releases = releases;
	}

	/** The topic also carries PaymentCompleted: the seat stays taken, nothing to do here. */
	@KafkaListener(topics = EventTopics.PAYMENT_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof PaymentFailed payment) {
			VersionRaceRetry.run("releasing the seat of enrollment " + payment.enrollmentId(),
					() -> releases.release(event.eventId(), payment));
		}
	}
}
