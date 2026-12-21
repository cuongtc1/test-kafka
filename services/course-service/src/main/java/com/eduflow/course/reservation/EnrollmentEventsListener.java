package com.eduflow.course.reservation;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentRequested;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.enrollment.events} in the {@code course-service} consumer group (application.yml) and
 * reserves seats, or gives back the seat of a cancelled enrollment.
 *
 * <p>
 * Each partition of the topic is read by one consumer of the group, in order. With {@code concurrency: 3}, three
 * threads read the three partitions in parallel, so two requests for the last seat of a course can really run at the
 * same time: the {@code @Version} of the course decides who gets it, and the loser is retried by
 * {@link VersionRaceRetry}.
 *
 * <p>
 * One listener for both events, on purpose. Two {@code @KafkaListener} methods on one topic in one group would share
 * its partitions, and each would miss the events of the other. Read together, the events of one enrollment (same key,
 * same partition) also stay in order: the cancellation never overtakes the request.
 */
@Component
public class EnrollmentEventsListener {

	private final SeatReservationService reservations;
	private final SeatReleaseService releases;

	public EnrollmentEventsListener(SeatReservationService reservations, SeatReleaseService releases) {
		this.reservations = reservations;
		this.releases = releases;
	}

	/** The topic also carries EnrollmentConfirmed: the seat stays taken, nothing to do here. */
	@KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
	public void on(EventEnvelope<?> event) {
		switch (event.payload()) {
			case EnrollmentRequested request -> VersionRaceRetry.run("reserving a seat in course " + request.courseId()
					+ " for enrollment " + request.enrollmentId(), () -> reservations.reserve(event.eventId(), request));
			case EnrollmentCancelled cancelled -> VersionRaceRetry.run("releasing the seat of enrollment "
					+ cancelled.enrollmentId(), () -> releases.release(event.eventId(), cancelled));
			default -> {
				// EnrollmentConfirmed
			}
		}
	}
}
