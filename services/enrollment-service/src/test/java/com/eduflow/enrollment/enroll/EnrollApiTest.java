package com.eduflow.enrollment.enroll;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.kafka.EventEnvelopeDeserializer;
import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.TestTokens;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.kafka.KafkaContainer;

/** POST /api/enrollments through the real security chain, against real PostgreSQL and Kafka containers. */
@IntegrationTest
class EnrollApiTest {

	private static final UUID STUDENT = UUID.fromString("00000000-0000-7000-8000-000000000011"); // TestTokens.student

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EnrollService enrollService;

	@Autowired
	private KafkaContainer kafka;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void aStudentEnrollsAndTheRequestGoesToKafkaThroughTheOutbox() throws Exception {
		UUID courseId = UUID.randomUUID();

		String json = enroll(tokens.student(), courseId).andExpect(status().isAccepted())
				.andExpect(jsonPath("$.courseId").value(courseId.toString()))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		UUID enrollmentId = UUID.fromString(JsonPath.read(json, "$.id"));

		assertThat(jdbc.queryForObject("SELECT student_id FROM enrollment WHERE id = ?", UUID.class, enrollmentId))
				.as("the student comes from the token").isEqualTo(STUDENT);
		UUID eventId = jdbc.queryForObject("SELECT event_id FROM outbox_event WHERE message_key = ?", UUID.class,
				enrollmentId.toString());
		assertThat(jdbc.queryForMap("SELECT event_type, event_id FROM enrollment_event WHERE enrollment_id = ?",
				enrollmentId)).as("the first line of the timeline").containsEntry("event_type", "ENROLLMENT_REQUESTED")
				.containsEntry("event_id", eventId);

		EventEnvelope<?> published = consume(enrollmentId.toString());
		assertThat(published.eventId()).as("the outbox row's id").isEqualTo(eventId);
		assertThat(published.payload()).isEqualTo(new EnrollmentRequested(enrollmentId, courseId, STUDENT));
		await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
				"SELECT published_at IS NOT NULL FROM outbox_event WHERE event_id = ?", Boolean.class, eventId));
	}

	@Test
	void aSecondRequestForTheSameCourseIsRefusedWhileTheFirstIsActive() throws Exception {
		UUID courseId = UUID.randomUUID();
		enroll(tokens.student(), courseId).andExpect(status().isAccepted());

		enroll(tokens.student(), courseId).andExpect(status().isConflict())
				.andExpect(jsonPath("$.messageKey").value("course-detail.error.alreadyEnrolled"))
				.andExpect(jsonPath("$.message").value("You are already enrolled in this course."));

		assertThat(eventsForCourse(courseId)).as("no event for the refused request").isOne();
	}

	@Test
	void aCancelledEnrollmentCanBeRequestedAgain() throws Exception {
		UUID courseId = UUID.randomUUID();
		enroll(tokens.student(), courseId).andExpect(status().isAccepted());
		jdbc.update("UPDATE enrollment SET status = 'CANCELLED' WHERE course_id = ?", courseId); // as the saga will

		enroll(tokens.student(), courseId).andExpect(status().isAccepted());

		assertThat(eventsForCourse(courseId)).isEqualTo(2);
	}

	@Test
	void twoRacingRequestsCreateOneEnrollment() throws Exception {
		UUID courseId = UUID.randomUUID();
		var start = new CountDownLatch(1);
		Callable<EnrollmentResponse> request = () -> {
			start.await();
			return enrollService.enroll(courseId, STUDENT);
		};
		List<Future<EnrollmentResponse>> results = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(2)) {
			results.add(executor.submit(request));
			results.add(executor.submit(request));
			start.countDown();
		}

		int accepted = 0;
		int refused = 0;
		for (Future<EnrollmentResponse> result : results) {
			try {
				result.get();
				accepted++;
			}
			catch (ExecutionException e) {
				assertThat(e.getCause()).isInstanceOf(BusinessException.class);
				refused++;
			}
		}
		assertThat(accepted).isOne();
		assertThat(refused).isOne();
		assertThat(eventsForCourse(courseId)).isOne();
	}

	@Test
	void theCourseIsRequired() throws Exception {
		mvc.perform(post("/api/enrollments").header(HttpHeaders.AUTHORIZATION, tokens.student())
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("courseId"))
				.andExpect(jsonPath("$.fieldErrors[0].messageKey").value("common.validation.required"));
	}

	@Test
	void onlyStudentsMayEnroll() throws Exception {
		UUID courseId = UUID.randomUUID();
		mvc.perform(post("/api/enrollments").contentType(MediaType.APPLICATION_JSON)
				.content("{\"courseId\":\"" + courseId + "\"}")).andExpect(status().isUnauthorized());
		enroll(tokens.admin(), courseId).andExpect(status().isForbidden());

		assertThat(eventsForCourse(courseId)).isZero();
	}

	private ResultActions enroll(String token, UUID courseId) throws Exception {
		return mvc.perform(post("/api/enrollments").header(HttpHeaders.AUTHORIZATION, token)
				.contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":\"" + courseId + "\"}"));
	}

	private int eventsForCourse(UUID courseId) {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE envelope -> 'payload' ->> 'courseId' = ?",
				Integer.class, courseId.toString());
	}

	/** Reads the enrollment topic from the start until the event with this key shows up. */
	private EventEnvelope<?> consume(String key) {
		var deserializer = new EventEnvelopeDeserializer();
		List<EventEnvelope<?>> found = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(Map.<String, Object>of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
				kafka.getBootstrapServers(), ConsumerConfig.GROUP_ID_CONFIG, "enroll-test-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new StringDeserializer(),
				new ByteArrayDeserializer())) {
			consumer.subscribe(List.of(EventTopics.ENROLLMENT_EVENTS));
			await().atMost(Duration.ofSeconds(30)).until(() -> {
				consumer.poll(Duration.ofMillis(200)).forEach(record -> {
					if (key.equals(record.key())) {
						found.add(deserializer.deserialize(record.topic(), record.value()));
					}
				});
				return !found.isEmpty();
			});
		}
		return found.getFirst();
	}
}
