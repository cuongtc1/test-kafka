package com.eduflow.course.reservation;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.common.message.MessageKey;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.SeatRejected;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.course.CourseMessageKey;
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
 * The course-service step of the enrollment saga: answers an {@code EnrollmentRequested} with {@code SeatReserved} or
 * {@code SeatRejected}.
 *
 * <p>
 * One transaction holds everything: the {@code processed_event} mark, the seat count, the reservation row and the
 * answer in the outbox. Either all of it is saved, or none of it, and the event can safely be processed again.
 */
@Service
public class SeatReservationService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "course-seat-reservation";

	private static final Logger log = LoggerFactory.getLogger(SeatReservationService.class);

	private final CourseRepository courses;
	private final SeatReservationRepository reservations;
	private final ProcessedEventGuard guard;
	private final OutboxWriter outbox;
	private final Clock clock;

	public SeatReservationService(CourseRepository courses, SeatReservationRepository reservations,
			ProcessedEventGuard guard, OutboxWriter outbox, Clock clock) {
		this.courses = courses;
		this.reservations = reservations;
		this.guard = guard;
		this.outbox = outbox;
		this.clock = clock;
	}

	/**
	 * Reserves a seat if the course is open and not full.
	 *
	 * @throws org.springframework.orm.ObjectOptimisticLockingFailureException
	 *             when another transaction changed the course since it was read here (another seat was taken). Nothing
	 *             was saved; the caller retries in a new transaction, which reads the course again.
	 */
	@Transactional
	public void reserve(UUID eventId, EnrollmentRequested request) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping EnrollmentRequested {}: already processed", eventId);
			return;
		}
		if (reservations.findById(request.enrollmentId())
				.filter(row -> row.getStatus() == SeatReservation.Status.CANCELLED).isPresent()) {
			log.warn("Ignoring the request of enrollment {}: it was cancelled in the meantime", request.enrollmentId());
			return;
		}
		Course course = courses.findById(request.courseId()).orElse(null);
		if (course == null || !course.isOpenForEnrollment()) {
			reject(request, CourseMessageKey.SAGA_COURSE_UNAVAILABLE);
			return;
		}
		if (course.getSeatsLeft() == 0) {
			reject(request, CourseMessageKey.SAGA_SEAT_UNAVAILABLE);
			return;
		}
		course.reserveSeat();
		reservations.save(
				new SeatReservation(request.enrollmentId(), course.getId(), request.studentId(), clock.instant()));
		// UPDATE course ... WHERE id = ? AND version = ?: the optimistic lock check, run now rather than at commit
		courses.flush();
		outbox.add(new SeatReserved(request.enrollmentId(), course.getId(), request.studentId(), course.getPrice()));
		log.info("Reserved a seat in course {} for enrollment {}: {} left", course.getId(), request.enrollmentId(),
				course.getSeatsLeft());
	}

	private void reject(EnrollmentRequested request, MessageKey reason) {
		outbox.add(new SeatRejected(request.enrollmentId(), request.courseId(), reason.code()));
		log.info("Rejected enrollment {} for course {}: {}", request.enrollmentId(), request.courseId(),
				reason.code());
	}
}
