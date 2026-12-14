package com.eduflow.course.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.TopicRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The seat reservation step of the saga: EnrollmentRequested sent to a real broker, answers read from the outbox.
 */
@IntegrationTest
class SeatReservationTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private EnrollmentRequestListener listener;

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TopicRepository topics;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TransactionTemplate transaction;

	@Test
	void aSeatIsReservedInAnOpenCourse() throws Exception {
		UUID courseId = course(3, true);
		UUID studentId = UUID.randomUUID();
		UUID enrollmentId = send(new EnrollmentRequested(UUID.randomUUID(), courseId, studentId));

		Map<String, Object> answer = awaitAnswer(enrollmentId);

		assertThat(answer).containsEntry("event_type", "SeatReserved")
				.containsEntry("message_key", courseId.toString()).containsEntry("price", "1500000")
				.containsEntry("student_id", studentId.toString());
		assertThat(reservedSeats(courseId)).isOne();
		assertThat(jdbc.queryForObject("SELECT status FROM seat_reservation WHERE enrollment_id = ?", String.class,
				enrollmentId)).isEqualTo("RESERVED");
	}

	@Test
	void aFullCourseRejectsTheRequest() throws Exception {
		UUID courseId = course(1, true);
		awaitAnswer(send(new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID())));

		Map<String, Object> answer = awaitAnswer(
				send(new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID())));

		assertThat(answer).containsEntry("event_type", "SeatRejected").containsEntry("reason_code",
				"saga.error.seatUnavailable");
		assertThat(reservedSeats(courseId)).isOne();
	}

	@Test
	void aDraftOrUnknownCourseRejectsTheRequest() throws Exception {
		UUID draft = course(10, false);
		UUID unknown = UUID.randomUUID();

		assertThat(awaitAnswer(send(new EnrollmentRequested(UUID.randomUUID(), draft, UUID.randomUUID()))))
				.containsEntry("event_type", "SeatRejected")
				.containsEntry("reason_code", "saga.error.courseUnavailable");
		assertThat(awaitAnswer(send(new EnrollmentRequested(UUID.randomUUID(), unknown, UUID.randomUUID()))))
				.containsEntry("event_type", "SeatRejected")
				.containsEntry("reason_code", "saga.error.courseUnavailable");
		assertThat(reservedSeats(draft)).isZero();
	}

	@Test
	void aRedeliveredEventReservesOnlyOnce() throws Exception {
		UUID courseId = course(5, true);
		var event = EventEnvelope.of(new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID()));

		listener.on(event);
		listener.on(event); // the same eventId again, as after a consumer crash before the offset commit

		assertThat(reservedSeats(courseId)).isOne();
		assertThat(answers(event.key())).isOne();
	}

	@Test
	void fiveStudentsRacingForTwoSeatsGetTwoSeats() throws Exception {
		UUID courseId = course(2, true);
		var start = new CountDownLatch(1);
		List<Future<?>> requests = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(5)) {
			for (int i = 0; i < 5; i++) {
				var event = EventEnvelope.of(new EnrollmentRequested(UUID.randomUUID(), courseId, UUID.randomUUID()));
				requests.add(executor.submit(() -> {
					start.await();
					listener.on(event); // with its retry on a lost version race
					return null;
				}));
			}
			start.countDown();
		}
		for (Future<?> request : requests) {
			request.get(); // none failed for good
		}

		assertThat(reservedSeats(courseId)).isEqualTo(2);
		assertThat(jdbc.queryForList("""
				SELECT event_type FROM outbox_event WHERE envelope -> 'payload' ->> 'courseId' = ?
				ORDER BY event_type
				""", String.class, courseId.toString())).containsExactly("SeatRejected", "SeatRejected",
				"SeatRejected", "SeatReserved", "SeatReserved");
	}

	private UUID course(int seats, boolean published) {
		return transaction.execute(status -> {
			var course = new Course(topics.findById(PROGRAMMING).orElseThrow(), "Saga " + UUID.randomUUID(),
					"Seats for the saga.", "Minh Pham", new BigDecimal("1500000"), seats, LocalDate.of(2028, 5, 3),
					LocalDate.of(2028, 6, 14));
			if (published) {
				course.publish();
			}
			return courses.save(course).getId();
		});
	}

	/** Publishes the request on eduflow.enrollment.events, as enrollment-service's outbox would. */
	private UUID send(EnrollmentRequested request) throws Exception {
		var event = EventEnvelope.of(request);
		kafka.send(event.topic(), event.key(), event).get();
		return request.enrollmentId();
	}

	/** Waits for the listener's answer to an enrollment, as saved in the outbox. */
	private Map<String, Object> awaitAnswer(UUID enrollmentId) {
		String id = enrollmentId.toString();
		await().atMost(Duration.ofSeconds(30)).until(() -> answers(id) == 1);
		return jdbc.queryForMap("""
				SELECT event_type, message_key, envelope -> 'payload' ->> 'reasonCode' AS reason_code,
					envelope -> 'payload' ->> 'price' AS price, envelope -> 'payload' ->> 'studentId' AS student_id
				FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?
				""", id);
	}

	private int answers(String enrollmentId) {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?",
				Integer.class, enrollmentId);
	}

	private int reservedSeats(UUID courseId) {
		return jdbc.queryForObject("SELECT reserved_seats FROM course WHERE id = ?", Integer.class, courseId);
	}
}
