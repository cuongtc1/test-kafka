package com.eduflow.enrollment.outcome;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.contracts.event.SeatRejected;
import com.eduflow.contracts.event.SeatReserved;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes the answers of the other saga steps in the {@code enrollment-service} group and ends each enrollment.
 *
 * <ul>
 * <li>{@code SeatRejected} (course): no seat, CANCELLED. No payment was attempted, nothing to compensate.</li>
 * <li>{@code PaymentCompleted} (payment): CONFIRMED.</li>
 * <li>{@code PaymentFailed} (payment): CANCELLED. course-service reads the same event and releases the seat: two
 * consumer groups each get every record of the topic.</li>
 * </ul>
 * {@code SeatReserved} only goes to the timeline: the enrollment stays PENDING until the payment answers.
 *
 * <p>
 * DB commit vs offset commit: the service transaction commits when its method returns; the container commits the
 * offset after this listener returns. A crash in between redelivers the record, and {@code processed_event} skips it.
 * An exception (unknown or already ended enrollment) rolls the transaction back and goes to the shared error handler:
 * redelivered, then sent to the DLT (AGENTS.md Rule 5).
 */
@Component
public class SagaOutcomeListener {

	private final EnrollmentOutcomeService outcomes;

	public SagaOutcomeListener(EnrollmentOutcomeService outcomes) {
		this.outcomes = outcomes;
	}

	/** The topic also carries CoursePublished and CourseUpdated: ignored here. */
	@KafkaListener(topics = EventTopics.COURSE_EVENTS)
	public void onCourseEvent(EventEnvelope<?> event) {
		switch (event.payload()) {
			case SeatReserved reserved -> outcomes.record(event, reserved.enrollmentId());
			case SeatRejected rejected -> outcomes.cancel(event, rejected.enrollmentId(), rejected.reasonCode());
			default -> {
				// course catalog events
			}
		}
	}

	@KafkaListener(topics = EventTopics.PAYMENT_EVENTS)
	public void onPaymentEvent(EventEnvelope<?> event) {
		switch (event.payload()) {
			case PaymentCompleted completed -> outcomes.confirm(event, completed.enrollmentId());
			case PaymentFailed failed -> outcomes.cancel(event, failed.enrollmentId(), failed.reasonCode());
			default -> {
				// no other event on this topic yet
			}
		}
	}
}
