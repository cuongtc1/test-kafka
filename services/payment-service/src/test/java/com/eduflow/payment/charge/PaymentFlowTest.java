package com.eduflow.payment.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.SeatRejected;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.payment.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** SeatReserved sent to a real broker; the payment and the answer are read from the database and the outbox. */
@IntegrationTest
class PaymentFlowTest {

	private static final BigDecimal PRICE = new BigDecimal("2500000");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private SeatReservedListener listener;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void anApprovedPaymentCompletesTheEnrollment() throws Exception {
		failureRate("0.00");
		UUID enrollmentId = send(new SeatReserved(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), PRICE));

		Map<String, Object> answer = awaitAnswer(enrollmentId);

		assertThat(answer).containsEntry("event_type", "PaymentCompleted")
				.containsEntry("message_key", enrollmentId.toString()).containsEntry("amount", "2500000");
		assertThat(jdbc.queryForMap("SELECT id, status, reason_code FROM payment WHERE enrollment_id = ?", enrollmentId))
				.containsEntry("status", "COMPLETED").containsEntry("reason_code", null)
				.containsEntry("id", UUID.fromString((String) answer.get("payment_id")));
	}

	@Test
	void aDeclinedPaymentFailsWithAReasonAndTheCourseToReleaseTheSeat() throws Exception {
		failureRate("1.00");
		UUID courseId = UUID.randomUUID();
		UUID enrollmentId = send(new SeatReserved(UUID.randomUUID(), courseId, UUID.randomUUID(), PRICE));

		Map<String, Object> answer = awaitAnswer(enrollmentId);

		assertThat(answer).containsEntry("event_type", "PaymentFailed").containsEntry("course_id",
				courseId.toString());
		assertThat((String) answer.get("reason_code")).isIn("saga.error.paymentDeclined",
				"saga.error.insufficientFunds", "saga.error.cardExpired");
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE enrollment_id = ?", String.class,
				enrollmentId)).isEqualTo("FAILED");
	}

	@Test
	void aRedeliveredSeatIsChargedOnce() {
		failureRate("0.00");
		var event = EventEnvelope.of(new SeatReserved(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), PRICE));

		listener.on(event);
		listener.on(event); // the same eventId again, as after a consumer crash before the offset commit

		String enrollmentId = event.payload().enrollmentId().toString();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM payment WHERE enrollment_id = ?::uuid", Integer.class,
				enrollmentId)).isOne();
		assertThat(answers(enrollmentId)).isOne();
	}

	@Test
	void otherCourseEventsAreIgnored() {
		listener.on(EventEnvelope.of(new SeatRejected(UUID.randomUUID(), UUID.randomUUID(), "saga.error.x")));

		assertThat(jdbc.queryForObject("SELECT count(*) FROM payment WHERE reason_code = 'saga.error.x'",
				Integer.class)).isZero();
	}

	private void failureRate(String rate) {
		jdbc.update("UPDATE payment_setting SET failure_rate = ?::numeric", rate);
	}

	private UUID send(SeatReserved seat) throws Exception {
		var event = EventEnvelope.of(seat);
		kafka.send(event.topic(), event.key(), event).get();
		return seat.enrollmentId();
	}

	private Map<String, Object> awaitAnswer(UUID enrollmentId) {
		String id = enrollmentId.toString();
		await().atMost(Duration.ofSeconds(30)).until(() -> answers(id) == 1);
		return jdbc.queryForMap("""
				SELECT event_type, message_key, envelope -> 'payload' ->> 'amount' AS amount,
					envelope -> 'payload' ->> 'paymentId' AS payment_id,
					envelope -> 'payload' ->> 'courseId' AS course_id,
					envelope -> 'payload' ->> 'reasonCode' AS reason_code
				FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?
				""", id);
	}

	private int answers(String enrollmentId) {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?",
				Integer.class, enrollmentId);
	}
}
