package com.eduflow.course.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.kafka.EventEnvelopeDeserializer;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.CourseUpdated;
import com.eduflow.contracts.event.EventPayload;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.admin.CourseAdminService;
import com.eduflow.course.admin.CourseRequest;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.CourseStatus;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;

/**
 * Course changes reach {@code eduflow.course.events} on a real broker through the outbox, read back by a plain
 * consumer.
 */
@IntegrationTest
class CourseEventPublishingTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");

	@Autowired
	private CourseAdminService admin;

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private KafkaContainer kafka;

	@Test
	void onlyChangesStudentsCanSeeArePublishedInOrder() {
		UUID id = admin.create(request("Draft title", 20)).id(); // a draft: nothing
		admin.update(id, request("Draft title, edited", 20)); // still a draft: nothing
		admin.publish(id); // CoursePublished
		admin.update(id, request("Live title", 25)); // CourseUpdated(published = true)
		assertThatThrownBy(() -> admin.publish(id)).isInstanceOf(BusinessException.class); // rolled back: nothing
		admin.unpublish(id); // CourseUpdated(published = false)
		admin.update(id, request("Back soon", 30)); // unpublished: nothing
		admin.publish(id); // CoursePublished, with everything edited while it was hidden

		List<ConsumerRecord<String, EventEnvelope<?>>> records = readCourseEvents(id, 4, Duration.ofSeconds(15));

		assertThat(records).extracting(record -> (EventPayload) record.value().payload()).containsExactly(
				new CoursePublished(id, "Draft title, edited", new BigDecimal("1500000"), 20),
				new CourseUpdated(id, "Live title", new BigDecimal("1500000"), 25, true),
				new CourseUpdated(id, "Live title", new BigDecimal("1500000"), 25, false),
				new CoursePublished(id, "Back soon", new BigDecimal("1500000"), 30));
		// Same key, same partition: this is what keeps the order
		assertThat(records).extracting(ConsumerRecord::key).containsOnly(id.toString());
		assertThat(records).extracting(ConsumerRecord::partition).containsOnly(records.getFirst().partition());
		assertThat(records).extracting(record -> record.value().type())
				.containsExactly("CoursePublished", "CourseUpdated", "CourseUpdated", "CoursePublished");
	}

	@Test
	void aRolledBackPublicationPublishesNothing() {
		UUID id = admin.create(request("Ghost course", 20)).id();

		transaction.executeWithoutResult(status -> {
			admin.publish(id); // joins this transaction, and so does its outbox row
			status.setRollbackOnly(); // something later in the same transaction failed
		});

		assertThat(courses.findById(id)).get().extracting(course -> course.getStatus()).isEqualTo(CourseStatus.DRAFT);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE message_key = ?", Integer.class,
				id.toString())).as("the outbox row was rolled back with the change").isZero();
		assertThat(readCourseEvents(id, 1, Duration.ofSeconds(3))).isEmpty();
	}

	private static CourseRequest request(String title, int totalSeats) {
		return new CourseRequest(PROGRAMMING, title, "Readable, testable code.", "Minh Pham", new BigDecimal("1500000"),
				totalSeats, LocalDate.of(2028, 5, 3), LocalDate.of(2028, 6, 14));
	}

	/**
	 * Reads the topic from the beginning with a fresh consumer group, keeping the records of one course. Stops at the
	 * timeout, or one second after {@code expected} records arrived (to catch any unexpected extra one).
	 */
	private List<ConsumerRecord<String, EventEnvelope<?>>> readCourseEvents(UUID courseId, int expected,
			Duration timeout) {
		Map<String, Object> config = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
				ConsumerConfig.GROUP_ID_CONFIG, "test-reader-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
		List<ConsumerRecord<String, EventEnvelope<?>>> found = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new EventEnvelopeDeserializer())) {
			consumer.subscribe(List.of(EventTopics.COURSE_EVENTS));
			long deadline = System.nanoTime() + timeout.toNanos();
			while (System.nanoTime() < deadline) {
				consumer.poll(Duration.ofMillis(200)).forEach(record -> {
					if (courseId.toString().equals(record.key())) {
						found.add(record);
					}
				});
				if (found.size() >= expected) {
					deadline = Math.min(deadline, System.nanoTime() + Duration.ofSeconds(1).toNanos());
				}
			}
		}
		return found;
	}
}
