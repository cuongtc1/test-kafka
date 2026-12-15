package com.eduflow.course.reservation;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.SeatReservation;
import com.eduflow.course.domain.SeatReservationRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The compensation of the enrollment saga: when the payment fails, the seat reserved for that enrollment goes back to
 * the course.
 *
 * <p>
 * A saga has no rollback across services: course-service committed the reservation long ago, in its own database.
 * Undoing it is a new, forward step (a "compensating transaction") triggered by an event, here {@code PaymentFailed}.
 */
@Service
public class SeatReleaseService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "course-seat-release";

	private static final Logger log = LoggerFactory.getLogger(SeatReleaseService.class);

	private final CourseRepository courses;
	private final SeatReservationRepository reservations;
	private final ProcessedEventGuard guard;
	private final Clock clock;

	public SeatReleaseService(CourseRepository courses, SeatReservationRepository reservations,
			ProcessedEventGuard guard, Clock clock) {
		this.courses = courses;
		this.reservations = reservations;
		this.guard = guard;
		this.clock = clock;
	}

	/**
	 * Releases the seat of the failed enrollment. Nothing is published: enrollment-service reads the same
	 * {@code PaymentFailed} and cancels the enrollment on its own.
	 *
	 * @throws IllegalStateException
	 *             when the enrollment holds no seat, or its seat was already released by another event: a bug or bad
	 *             data, not a case to hide. Nothing is saved and the record ends up in the DLT.
	 * @throws org.springframework.orm.ObjectOptimisticLockingFailureException
	 *             when another transaction changed the course meanwhile: the caller retries in a new transaction
	 */
	@Transactional
	public void release(UUID eventId, PaymentFailed payment) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping PaymentFailed {}: already processed", eventId);
			return;
		}
		SeatReservation reservation = reservations.findById(payment.enrollmentId())
				.orElseThrow(() -> new IllegalStateException("No seat reserved for enrollment "
						+ payment.enrollmentId()));
		Course course = courses.findById(reservation.getCourseId()).orElseThrow(
				() -> new IllegalStateException("Course " + reservation.getCourseId() + " of a reservation is gone"));
		reservation.release(clock.instant());
		course.releaseSeat();
		// No save(): both entities are managed, Hibernate writes their changes (dirty checking). The flush runs the
		// UPDATE course ... WHERE version = ? now, so a lost race surfaces here and not at commit.
		courses.flush();
		log.info("Released the seat of enrollment {} in course {}: {} left", payment.enrollmentId(), course.getId(),
				course.getSeatsLeft());
	}
}
