package com.eduflow.enrollment.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.domain.StudentInfo;
import com.eduflow.enrollment.domain.StudentInfoRepository;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

/** The local copy of student names, filled from user-service's events. */
@IntegrationTest
class StudentDirectoryTest {

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private UserEventsListener listener;

	@Autowired
	private StudentInfoRepository students;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aSignUpIsCopiedFromTheEvent() throws Exception {
		UUID userId = UUID.randomUUID();
		var event = EventEnvelope.of(new UserRegistered(userId, "dung@example.com", "Dung Pham"));
		kafka.send(event.topic(), event.key(), event).get();

		await().atMost(Duration.ofSeconds(30)).until(() -> students.existsById(userId));
		StudentInfo student = students.findById(userId).orElseThrow();
		assertThat(student.getFullName()).isEqualTo("Dung Pham");
		assertThat(student.getEmail()).isEqualTo("dung@example.com");
	}

	@Test
	void aRedeliveredEventIsSkipped() {
		UUID userId = UUID.randomUUID();
		var event = EventEnvelope.of(new UserRegistered(userId, "em@example.com", "Em Vo"));

		listener.on(event);
		jdbc.update("UPDATE student_info SET full_name = 'Changed meanwhile' WHERE student_id = ?", userId);
		listener.on(event); // same eventId: processed_event says it is done, the copy is not touched

		assertThat(students.findById(userId).orElseThrow().getFullName()).isEqualTo("Changed meanwhile");
	}

	@Test
	void theDevSeedKnowsTheDemoStudents() {
		assertThat(students.findById(UUID.fromString("00000000-0000-7000-8000-000000000011")))
				.map(StudentInfo::getFullName).contains("An Nguyen");
	}
}
