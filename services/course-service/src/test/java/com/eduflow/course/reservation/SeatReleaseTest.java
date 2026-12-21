package com.eduflow.course.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.TopicRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The compensation step: a seat is reserved, then PaymentFailed or EnrollmentCancelled gives it back to the course. */
@IntegrationTest
class SeatReleaseTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");
	private static final String DECLINED = "saga.error.paymentDeclined";
	private static final String BY_ADMIN = "saga.error.cancelledByAdmin";

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private EnrollmentEventsListener reservations;

	@Autowired
	private PaymentFailedListener listener;

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TopicRepository topics;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TransactionTemplate transaction;

	@Test
	void aFailedPaymentReleasesTheSeat() throws Exception {
		UUID courseId = course();
		UUID enrollmentId = reserve(courseId);
		assertThat(reservedSeats(courseId)).isOne();

		var event = EventEnvelope.of(new PaymentFailed(enrollmentId, courseId, DECLINED));
		kafka.send(event.topic(), event.key(), event).get();

		await().atMost(Duration.ofSeconds(30)).until(() -> "RELEASED".equals(reservation(enrollmentId).get("status")));
		assertThat(reservation(enrollmentId).get("released_at")).isNotNull();
		assertThat(reservedSeats(courseId)).isZero();
	}

	@Test
	void aRedeliveredFailureReleasesOnlyOnce() {
		UUID courseId = course();
		UUID enrollmentId = reserve(courseId);
		reserve(courseId); // a second student keeps a seat
		var event = EventEnvelope.of(new PaymentFailed(enrollmentId, courseId, DECLINED));

		listener.on(event);
		listener.on(event); // the same eventId again, as after a consumer crash before the offset commit

		assertThat(reservedSeats(courseId)).isOne();
	}

	@Test
	void aCompletedPaymentKeepsTheSeat() {
		UUID courseId = course();
		UUID enrollmentId = reserve(courseId);

		listener.on(EventEnvelope.of(new PaymentCompleted(enrollmentId, UUID.randomUUID(), new BigDecimal("1500000"))));

		assertThat(reservedSeats(courseId)).isOne();
		assertThat(reservation(enrollmentId)).containsEntry("status", "RESERVED");
	}

	@Test
	void aFailureWithoutAReservationIsABugAndNothingIsSaved() {
		UUID courseId = course();
		var unknown = EventEnvelope.of(new PaymentFailed(UUID.randomUUID(), courseId, DECLINED));

		assertThatThrownBy(() -> listener.on(unknown)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("No seat reserved");
		assertThat(reservedSeats(courseId)).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE event_id = ?", Integer.class,
				unknown.eventId())).as("rolled back with the rest: a retry runs again").isZero();
	}

	@Test
	void aCancelledEnrollmentGivesItsSeatBack() throws Exception {
		UUID courseId = course();
		UUID enrollmentId = reserve(courseId);

		var event = cancelled(enrollmentId, courseId);
		kafka.send(event.topic(), event.key(), event).get();

		await().atMost(Duration.ofSeconds(30)).until(() -> "RELEASED".equals(reservation(enrollmentId).get("status")));
		assertThat(reservedSeats(courseId)).isZero();
	}

	@Test
	void theFailureAndTheCancellationItCausedReleaseOneSeatWhateverTheirOrder() {
		UUID courseId = course();
		UUID failureFirst = reserve(courseId);
		UUID cancellationFirst = reserve(courseId);
		reserve(courseId); // a third student keeps a seat

		listener.on(EventEnvelope.of(new PaymentFailed(failureFirst, courseId, DECLINED)));
		reservations.on(cancelled(failureFirst, courseId));
		reservations.on(cancelled(cancellationFirst, courseId));
		listener.on(EventEnvelope.of(new PaymentFailed(cancellationFirst, courseId, DECLINED)));

		assertThat(reservedSeats(courseId)).isOne();
	}

	@Test
	void aRequestReplayedAfterTheCancellationTakesNoSeat() {
		UUID courseId = course();
		// The request was stuck in the DLT when the admin cancelled, then somebody replayed it
		var request = new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID());

		reservations.on(cancelled(request.enrollmentId(), courseId));
		reservations.on(EventEnvelope.of(request));

		assertThat(reservedSeats(courseId)).isZero();
		assertThat(reservation(request.enrollmentId())).containsEntry("status", "CANCELLED");
		assertThat(jdbc.queryForObject(
				"SELECT count(*) FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?", Integer.class,
				request.enrollmentId().toString())).as("no SeatReserved: no payment is started").isZero();
	}

	@Test
	void cancellingAnEnrollmentOfAnUnknownCourseIsNoError() {
		UUID enrollmentId = UUID.randomUUID();

		reservations.on(cancelled(enrollmentId, UUID.randomUUID()));

		assertThat(jdbc.queryForObject("SELECT count(*) FROM seat_reservation WHERE enrollment_id = ?", Integer.class,
				enrollmentId)).isZero();
	}

	private static EventEnvelope<EnrollmentCancelled> cancelled(UUID enrollmentId, UUID courseId) {
		return EventEnvelope.of(new EnrollmentCancelled(enrollmentId, courseId, UUID.randomUUID(), BY_ADMIN));
	}

	private UUID course() {
		return transaction.execute(status -> {
			var course = new Course(topics.findById(PROGRAMMING).orElseThrow(), "Release " + UUID.randomUUID(),
					"Seats for the compensation.", "Minh Pham", new BigDecimal("1500000"), 5, LocalDate.of(2028, 5, 3),
					LocalDate.of(2028, 6, 14));
			course.publish();
			return courses.save(course).getId();
		});
	}

	/** Reserves a seat through the reservation step, as a real EnrollmentRequested would. */
	private UUID reserve(UUID courseId) {
		var request = new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID());
		reservations.on(EventEnvelope.of(request));
		return request.enrollmentId();
	}

	private Map<String, Object> reservation(UUID enrollmentId) {
		return jdbc.queryForMap("SELECT status, released_at FROM seat_reservation WHERE enrollment_id = ?",
				enrollmentId);
	}

	private int reservedSeats(UUID courseId) {
		return jdbc.queryForObject("SELECT reserved_seats FROM course WHERE id = ?", Integer.class, courseId);
	}
}
