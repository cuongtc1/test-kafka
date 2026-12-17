package com.eduflow.notification.inbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.email.EnrollmentEventsListener;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** In-app notifications created from events. Each test uses its own user. */
@IntegrationTest
class InboxTest {

	/** From the dev seed copy (V1_1): a known student and course title. */
	private static final UUID STUDENT = UUID.fromString("00000000-0000-7000-8000-000000000011");
	private static final UUID KAFKA_COURSE = UUID.fromString("00000000-0000-7000-8000-000000000203");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private EnrollmentEventsListener enrollmentListener;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aNewUserFindsAWelcomeNotification() throws Exception {
		UUID userId = UUID.randomUUID();
		var event = EventEnvelope.of(new UserRegistered(userId, "minh@example.com", "Minh Ho"));
		kafka.send(event.topic(), event.key(), event).get();

		await().atMost(Duration.ofSeconds(30)).until(() -> rows(userId).size() == 1);
		assertThat(rows(userId).getFirst()).containsEntry("type", "WELCOME").containsEntry("args", "[\"Minh Ho\"]")
				.containsEntry("read_at", null);
	}

	@Test
	void theEndOfASagaIsNotifiedWithTheCourseAndTheReason() {
		UUID confirmed = UUID.randomUUID();
		UUID cancelled = UUID.randomUUID();

		enrollmentListener.on(EventEnvelope.of(new EnrollmentConfirmed(confirmed, KAFKA_COURSE, STUDENT)));
		enrollmentListener.on(EventEnvelope.of(
				new EnrollmentCancelled(cancelled, KAFKA_COURSE, STUDENT, "saga.error.seatUnavailable")));

		List<Map<String, Object>> latest = jdbc.queryForList("""
				SELECT type, args::text AS args, course_id, reason_code FROM notification
				WHERE user_id = ? ORDER BY created_at DESC LIMIT 2
				""", STUDENT);
		assertThat(latest.get(0)).containsEntry("type", "ENROLLMENT_CANCELLED")
				.containsEntry("args", "[\"Apache Kafka for Developers\"]").containsEntry("course_id", KAFKA_COURSE)
				.containsEntry("reason_code", "saga.error.seatUnavailable");
		assertThat(latest.get(1)).containsEntry("type", "ENROLLMENT_CONFIRMED").containsEntry("reason_code", null);
	}

	@Test
	void aRedeliveredEventAddsOneNotification() {
		var event = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(), KAFKA_COURSE, STUDENT));
		int before = count(STUDENT);

		enrollmentListener.on(event);
		enrollmentListener.on(event); // the same eventId again, as after a consumer crash before the offset commit

		assertThat(count(STUDENT)).isEqualTo(before + 1);
	}

	private List<Map<String, Object>> rows(UUID userId) {
		return jdbc.queryForList("SELECT type, args::text AS args, read_at FROM notification WHERE user_id = ?",
				userId);
	}

	private int count(UUID userId) {
		return jdbc.queryForObject("SELECT count(*) FROM notification WHERE user_id = ?", Integer.class, userId);
	}
}
