package com.eduflow.course.reservation;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.EnrollmentCancelled;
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
 * The compensation of the enrollment saga: when the payment fails or an admin cancels the enrollment, the seat reserved
 * for it goes back to the course.
 *
 * <p>
 * A saga has no rollback across services: course-service committed the reservation long ago, in its own database.
 * Undoing it is a new, forward step (a "compensating transaction") triggered by an event, here
 * {@code PaymentFailed} or {@code EnrollmentCancelled}.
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
	 *             when the enrollment never had a seat: a payment without a seat is a bug or bad data, not a case to
	 *             hide. Nothing is saved and the record ends up in the DLT.
	 * @throws org.springframework.orm.ObjectOptimisticLockingFailureException
	 *             when another transaction changed the course meanwhile: the caller retries in a new transaction
	 */
	@Transactional
	public void release(UUID eventId, PaymentFailed payment) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping PaymentFailed {}: already processed", eventId);
			return;
		}
		giveBack(reservations.findById(payment.enrollmentId()).orElseThrow(
				() -> new IllegalStateException("No seat reserved for enrollment " + payment.enrollmentId())));
	}

	/**
	 * Releases the seat of a cancelled enrollment, if it still holds one. This event follows every cancellation:
	 * <ul>
	 * <li>by an admin: the only event that tells about it, the seat is released here;</li>
	 * <li>after a failed payment: {@code PaymentFailed} says the same on another topic, whichever is read first
	 * releases the seat;</li>
	 * <li>after a rejected seat: there is nothing to release.</li>
	 * </ul>
	 * Without a reservation, the cancellation is remembered: an {@code EnrollmentRequested} replayed from the DLT later
	 * would otherwise take a seat that nobody gives back.
	 *
	 * @throws org.springframework.orm.ObjectOptimisticLockingFailureException
	 *             when another transaction changed the course meanwhile: the caller retries in a new transaction
	 */
	@Transactional
	public void release(UUID eventId, EnrollmentCancelled cancelled) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping EnrollmentCancelled {}: already processed", eventId);
			return;
		}
		reservations.findById(cancelled.enrollmentId()).ifPresentOrElse(this::giveBack, () -> {
			// An unknown course has no row to point to; a replayed request for it is rejected anyway
			if (courses.existsById(cancelled.courseId())) {
				reservations.save(SeatReservation.cancelledBeforehand(cancelled.enrollmentId(), cancelled.courseId(),
						cancelled.studentId()));
			}
		});
	}

	private void giveBack(SeatReservation reservation) {
		if (reservation.getStatus() != SeatReservation.Status.RESERVED) {
			log.info("Enrollment {} holds no seat any more ({}): nothing to release", reservation.getId(),
					reservation.getStatus());
			return;
		}
		Course course = courses.findById(reservation.getCourseId()).orElseThrow(
				() -> new IllegalStateException("Course " + reservation.getCourseId() + " of a reservation is gone"));
		reservation.release(clock.instant());
		course.releaseSeat();
		// No save(): both entities are managed, Hibernate writes their changes (dirty checking). The flush runs the
		// UPDATE course ... WHERE version = ? now, so a lost race surfaces here and not at commit. Two events releasing
		// the same seat at once also meet on that version: the loser retries and finds the seat RELEASED.
		courses.flush();
		log.info("Released the seat of enrollment {} in course {}: {} left", reservation.getId(), course.getId(),
				course.getSeatsLeft());
	}
}
