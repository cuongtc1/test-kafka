package com.eduflow.notification.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.CourseUpdated;
import com.eduflow.contracts.event.EventPayload;
import com.eduflow.contracts.event.SeatRejected;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** The local copies of users and courses, filled from events sent to a real broker. */
@IntegrationTest
class DirectoryTest {

	private static final BigDecimal PRICE = new BigDecimal("1500000");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private CourseEventsListener courseListener;

	@Autowired
	private UserEventsListener userListener;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aRegisteredUserBecomesAContact() throws Exception {
		UUID userId = UUID.randomUUID();

		send(new UserRegistered(userId, "dung@example.com", "Dung Pham"));

		await().atMost(Duration.ofSeconds(30)).until(() -> contacts(userId).size() == 1);
		assertThat(contacts(userId)).containsExactly("dung@example.com Dung Pham");
	}

	@Test
	void aPublishedCourseIsCopiedAndAnUpdateReplacesItsTitle() throws Exception {
		UUID courseId = UUID.randomUUID();
		send(new CoursePublished(courseId, "Kafka Streams", PRICE, 20));
		await().atMost(Duration.ofSeconds(30)).until(() -> title(courseId).size() == 1);

		send(new CourseUpdated(courseId, "Kafka Streams in Depth", PRICE, 20, true));

		await().atMost(Duration.ofSeconds(30)).until(() -> title(courseId).equals(List.of("Kafka Streams in Depth")));
	}

	@Test
	void aRedeliveredEventIsAppliedOnceAndOtherEventsAreIgnored() {
		UUID userId = UUID.randomUUID();
		var event = EventEnvelope.of(new UserRegistered(userId, "lan@example.com", "Lan Vo"));

		userListener.on(event);
		userListener.on(event); // the same eventId again, as after a consumer crash before the offset commit
		courseListener.on(EventEnvelope.of(new SeatRejected(UUID.randomUUID(), UUID.randomUUID(), "saga.error.x")));

		assertThat(contacts(userId)).hasSize(1);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_event WHERE event_id = ? AND consumer = ?", Integer.class,
				event.eventId(), DirectoryService.CONTACT_CONSUMER)).isOne();
	}

	private void send(EventPayload payload) throws Exception {
		var event = EventEnvelope.of(payload);
		kafka.send(event.topic(), event.key(), event).get();
	}

	private List<String> contacts(UUID userId) {
		return jdbc.queryForList("SELECT email || ' ' || full_name FROM user_contact WHERE user_id = ?", String.class,
				userId);
	}

	private List<String> title(UUID courseId) {
		return jdbc.queryForList("SELECT title FROM course_info WHERE course_id = ?", String.class, courseId);
	}
}
