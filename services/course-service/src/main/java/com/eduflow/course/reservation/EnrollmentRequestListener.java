package com.eduflow.course.reservation;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.enrollment.events} in the {@code course-service} consumer group (application.yml) and
 * reserves seats.
 *
 * <p>
 * Each partition of the topic is read by one consumer of the group, in order. With {@code concurrency: 3}, three
 * threads read the three partitions in parallel, so two requests for the last seat of a course can really run at the
 * same time: the {@code @Version} of the course decides who gets it.
 *
 * <p>
 * Retries, from the inside out:
 * <ol>
 * <li>A lost race on the course version: retried here at once, up to {@value #ATTEMPTS} times, each time in a new
 * transaction that reads the new seat count. Usually solved in milliseconds.</li>
 * <li>Anything still failing is thrown: the shared Kafka error handler redelivers the record (1 s apart), then sends it
 * to {@code eduflow.enrollment.events.DLT} (AGENTS.md Rule 5). Never swallowed.</li>
 * </ol>
 */
@Component
public class EnrollmentRequestListener {

	static final int ATTEMPTS = 3;

	private static final Logger log = LoggerFactory.getLogger(EnrollmentRequestListener.class);

	private final SeatReservationService reservations;

	public EnrollmentRequestListener(SeatReservationService reservations) {
		this.reservations = reservations;
	}

	/** The topic also carries EnrollmentConfirmed and EnrollmentCancelled: this step ignores them. */
	@KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof EnrollmentRequested request) {
			reserveWithRetry(event, request);
		}
	}

	private void reserveWithRetry(EventEnvelope<?> event, EnrollmentRequested request) {
		for (int attempt = 1;; attempt++) {
			try {
				reservations.reserve(event.eventId(), request);
				return;
			}
			catch (ObjectOptimisticLockingFailureException e) {
				if (attempt == ATTEMPTS) {
					throw e;
				}
				log.info("Course {} changed while reserving for enrollment {} (attempt {}): retrying",
						request.courseId(), request.enrollmentId(), attempt);
			}
		}
	}
}
