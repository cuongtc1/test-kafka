package com.eduflow.notification.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.contracts.event.EventPayload;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.Mailpit;
import com.eduflow.notification.Mailpit.Mail;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** Events sent to a real broker; the emails are read back from a real Mailpit. Each test uses its own student. */
@IntegrationTest
class EmailFlowTest {

	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private EnrollmentEventsListener enrollmentListener;

	@Autowired
	private Mailpit mailpit;

	@Autowired
	private JdbcTemplate jdbc;

	private UUID studentId;
	private String email;

	@BeforeEach
	void setUp() {
		studentId = UUID.randomUUID();
		email = "student-" + studentId + "@example.com";
	}

	@Test
	void aNewStudentIsWelcomed() throws Exception {
		send(new UserRegistered(studentId, email, "Dung Pham"));

		Mail welcome = awaitMail(email);
		assertThat(welcome.from()).isEqualTo("no-reply@eduflow.local");
		assertThat(welcome.subject()).isEqualTo("Welcome to EduFlow, Dung Pham");
		assertThat(welcome.text()).startsWith("Hello Dung Pham,").contains("log in with " + email);
	}

	@Test
	void aConfirmedEnrollmentIsAnnouncedWithTheCourseTitle() throws Exception {
		UUID courseId = registeredStudentAndCourse("Kafka Streams");

		send(new EnrollmentConfirmed(UUID.randomUUID(), courseId, studentId));

		await().atMost(TIMEOUT).until(() -> mailpit.inbox(email).size() == 2);
		assertThat(mailpit.inbox(email).getFirst()).satisfies(mail -> {
			assertThat(mail.subject()).isEqualTo("You are enrolled in Kafka Streams");
			assertThat(mail.text()).contains("you are enrolled in Kafka Streams.");
		});
	}

	@Test
	void aCancelledEnrollmentQuotesTheReason() throws Exception {
		UUID courseId = registeredStudentAndCourse("Event Sourcing Workshop");

		send(new EnrollmentCancelled(UUID.randomUUID(), courseId, studentId, "saga.error.seatUnavailable"));

		await().atMost(TIMEOUT).until(() -> mailpit.inbox(email).size() == 2);
		assertThat(mailpit.inbox(email).getFirst()).satisfies(mail -> {
			assertThat(mail.subject()).isEqualTo("Your enrollment in Event Sourcing Workshop was cancelled");
			assertThat(mail.text()).contains("Reason: All seats of this course are taken.");
		});
	}

	@Test
	void aRedeliveredOutcomeSendsOneEmail() throws Exception {
		UUID courseId = registeredStudentAndCourse("Kafka Connect");
		var event = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(), courseId, studentId));

		enrollmentListener.on(event);
		enrollmentListener.on(event); // the same eventId again, as after a consumer crash before the offset commit

		assertThat(mailpit.inbox(email)).hasSize(2); // welcome + one confirmation
	}

	@Test
	void anUnknownStudentIsRetriedThenSentToTheDltNotSkipped() {
		var event = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(),
				UUID.fromString("00000000-0000-7000-8000-000000000203"), studentId)); // no contact for this student

		assertThatThrownBy(() -> enrollmentListener.on(event)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("No contact for user " + studentId);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE event_id = ? AND consumer = ?",
				Integer.class, event.eventId(), EnrollmentMailService.CONSUMER)).as("rolled back: the retry runs again")
				.isZero();
	}

	/** The copies an enrollment email needs, through their real events: returns the course id. */
	private UUID registeredStudentAndCourse(String title) throws Exception {
		UUID courseId = UUID.randomUUID();
		send(new UserRegistered(studentId, email, "Dung Pham"));
		send(new CoursePublished(courseId, title, new BigDecimal("1500000"), 20));
		awaitMail(email); // the welcome email: the contact is saved by then
		await().atMost(TIMEOUT).until(() -> jdbc.queryForObject("SELECT count(*) FROM course_info WHERE course_id = ?",
				Integer.class, courseId) == 1);
		return courseId;
	}

	private void send(EventPayload payload) throws Exception {
		var event = EventEnvelope.of(payload);
		kafka.send(event.topic(), event.key(), event).get();
	}

	private Mail awaitMail(String address) {
		await().atMost(TIMEOUT).until(() -> !mailpit.inbox(address).isEmpty());
		List<Mail> inbox = mailpit.inbox(address);
		return inbox.getLast();
	}
}
