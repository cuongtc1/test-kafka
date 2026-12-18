package com.eduflow.enrollment.outcome;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EventPayload;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.contracts.event.SeatRejected;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** The saga answers sent to a real broker; the enrollment and its outcome event are read from the database. */
@IntegrationTest
class SagaOutcomeTest {

	private static final BigDecimal PRICE = new BigDecimal("1500000");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private SagaOutcomeListener listener;

	@Autowired
	private EnrollmentRepository enrollments;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aCompletedPaymentConfirmsTheEnrollment() throws Exception {
		Enrollment enrollment = pending();

		send(new PaymentCompleted(enrollment.getId(), UUID.randomUUID(), PRICE));

		Map<String, Object> outcome = awaitOutcome(enrollment.getId());
		assertThat(outcome).containsEntry("event_type", "EnrollmentConfirmed")
				.containsEntry("message_key", enrollment.getId().toString())
				.containsEntry("student_id", enrollment.getStudentId().toString());
		assertThat(row(enrollment.getId())).containsEntry("status", "CONFIRMED").containsEntry("reason_code", null);
		assertThat(timeline(enrollment.getId())).containsExactly("PAYMENT_COMPLETED", "ENROLLMENT_CONFIRMED");
	}

	@Test
	void aFailedPaymentCancelsTheEnrollmentWithItsReason() throws Exception {
		Enrollment enrollment = pending();

		send(new PaymentFailed(enrollment.getId(), enrollment.getCourseId(), "saga.error.cardExpired"));

		assertThat(awaitOutcome(enrollment.getId())).containsEntry("event_type", "EnrollmentCancelled")
				.containsEntry("reason_code", "saga.error.cardExpired");
		assertThat(row(enrollment.getId())).containsEntry("status", "CANCELLED").containsEntry("reason_code",
				"saga.error.cardExpired");
		assertThat(jdbc.queryForList("SELECT reason_code FROM enrollment_event WHERE enrollment_id = ?", String.class,
				enrollment.getId())).as("the answer and the outcome both keep the reason")
				.containsExactly("saga.error.cardExpired", "saga.error.cardExpired");
	}

	@Test
	void aRejectedSeatCancelsTheEnrollment() throws Exception {
		Enrollment enrollment = pending();

		send(new SeatRejected(enrollment.getId(), enrollment.getCourseId(), "saga.error.seatUnavailable"));

		assertThat(awaitOutcome(enrollment.getId())).containsEntry("event_type", "EnrollmentCancelled")
				.containsEntry("reason_code", "saga.error.seatUnavailable");
	}

	@Test
	void aReservedSeatLeavesTheEnrollmentPending() {
		Enrollment enrollment = pending();

		listener.onCourseEvent(EventEnvelope.of(
				new SeatReserved(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId(), PRICE)));

		assertThat(row(enrollment.getId())).containsEntry("status", "PENDING");
		assertThat(outcomes(enrollment.getId())).isZero();
		assertThat(timeline(enrollment.getId())).containsExactly("SEAT_RESERVED");
	}

	@Test
	void aSeatAnswerReadAfterThePaymentTakesItsPlaceInTheTimeline() {
		Enrollment enrollment = pending();
		// course-service sends SeatReserved first, but this service reads the two topics with separate listeners
		var reserved = earlier(EventEnvelope.of(
				new SeatReserved(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId(), PRICE)));
		var paid = EventEnvelope.of(new PaymentCompleted(enrollment.getId(), UUID.randomUUID(), PRICE));

		listener.onPaymentEvent(paid);
		listener.onCourseEvent(reserved);

		assertThat(timeline(enrollment.getId())).as("ordered by when each event occurred, not when it was read")
				.containsExactly("SEAT_RESERVED", "PAYMENT_COMPLETED", "ENROLLMENT_CONFIRMED");
	}

	@Test
	void aRedeliveredOutcomeIsAppliedOnce() {
		Enrollment enrollment = pending();
		var event = EventEnvelope.of(new PaymentCompleted(enrollment.getId(), UUID.randomUUID(), PRICE));

		listener.onPaymentEvent(event);
		listener.onPaymentEvent(event); // the same eventId again, as after a consumer crash before the offset commit

		assertThat(outcomes(enrollment.getId())).isOne();
		assertThat(timeline(enrollment.getId())).hasSize(2);
	}

	@Test
	void aSecondOutcomeOrAnUnknownEnrollmentIsABugAndNothingIsSaved() {
		Enrollment enrollment = pending();
		listener.onPaymentEvent(EventEnvelope.of(new PaymentCompleted(enrollment.getId(), UUID.randomUUID(), PRICE)));
		var late = EventEnvelope.of(new PaymentFailed(enrollment.getId(), enrollment.getCourseId(), "saga.error.x"));
		var unknown = EventEnvelope.of(new PaymentFailed(UUID.randomUUID(), UUID.randomUUID(), "saga.error.x"));

		assertThatThrownBy(() -> listener.onPaymentEvent(late)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("already CONFIRMED");
		assertThatThrownBy(() -> listener.onPaymentEvent(unknown)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Unknown enrollment");
		assertThat(row(enrollment.getId())).containsEntry("status", "CONFIRMED");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE event_id IN (?, ?)", Integer.class,
				late.eventId(), unknown.eventId())).as("rolled back with the rest: a retry runs again").isZero();
		assertThat(timeline(enrollment.getId())).doesNotContain("PAYMENT_FAILED");
	}

	private Enrollment pending() {
		return enrollments.saveAndFlush(Enrollment.request(UUID.randomUUID(), UUID.randomUUID()));
	}

	/** Publishes the answer on its topic, as the course or payment outbox would. */
	private void send(EventPayload payload) throws Exception {
		var event = EventEnvelope.of(payload);
		kafka.send(event.topic(), event.key(), event).get();
	}

	private Map<String, Object> row(UUID enrollmentId) {
		return jdbc.queryForMap("SELECT status, reason_code FROM enrollment WHERE id = ?", enrollmentId);
	}

	/** Waits for the outcome event of an enrollment, as saved in the outbox. */
	private Map<String, Object> awaitOutcome(UUID enrollmentId) {
		await().atMost(Duration.ofSeconds(30)).until(() -> outcomes(enrollmentId) == 1);
		return jdbc.queryForMap("""
				SELECT event_type, message_key, envelope -> 'payload' ->> 'reasonCode' AS reason_code,
					envelope -> 'payload' ->> 'studentId' AS student_id
				FROM outbox_event
				WHERE envelope -> 'payload' ->> 'enrollmentId' = ?
					AND event_type IN ('EnrollmentConfirmed', 'EnrollmentCancelled')
				""", enrollmentId.toString());
	}

	/** The same event, one second older: two events created in a row may get the same microsecond. */
	private static <T extends EventPayload> EventEnvelope<T> earlier(EventEnvelope<T> event) {
		return new EventEnvelope<>(event.eventId(), event.type(), event.version(), event.occurredAt().minusSeconds(1),
				event.payload());
	}

	private List<String> timeline(UUID enrollmentId) {
		return jdbc.queryForList("SELECT event_type FROM enrollment_event WHERE enrollment_id = ? ORDER BY occurred_at, id",
				String.class, enrollmentId);
	}

	private int outcomes(UUID enrollmentId) {
		return jdbc.queryForObject("""
				SELECT count(*) FROM outbox_event
				WHERE envelope -> 'payload' ->> 'enrollmentId' = ?
					AND event_type IN ('EnrollmentConfirmed', 'EnrollmentCancelled')
				""", Integer.class, enrollmentId.toString());
	}
}
