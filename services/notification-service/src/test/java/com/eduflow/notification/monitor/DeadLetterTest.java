package com.eduflow.notification.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.TestTokens;
import com.eduflow.notification.monitor.DeadLetterService.DeadLetterResponse;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** A record that keeps failing ends on the DLT; once the cause is fixed, an admin sends it back. */
@IntegrationTest
class DeadLetterTest {

	private static final Duration WAIT = Duration.ofSeconds(30);

	/** From the dev seed copy (V1_1): a student this service knows. */
	private static final UUID STUDENT = UUID.fromString("00000000-0000-7000-8000-000000000011");

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private DeadLetterService deadLetters;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void aFixedMessageIsReplayedOnceAndProcessed() throws Exception {
		// A course this service has no title for: the inbox step fails three times, then the record is dead-lettered
		UUID courseId = UUID.randomUUID();
		var event = EventEnvelope.of(
				new EnrollmentCancelled(UUID.randomUUID(), courseId, STUDENT, "saga.error.seatUnavailable"));
		kafka.send(event.topic(), event.key(), event).get();

		DeadLetterResponse dead = await().atMost(WAIT).until(() -> find(event.eventId()), d -> d != null);
		assertThat(dead.topic()).isEqualTo(EventTopics.dlt(EventTopics.ENROLLMENT_EVENTS));
		assertThat(dead.originalTopic()).isEqualTo(EventTopics.ENROLLMENT_EVENTS);
		assertThat(dead.type()).isEqualTo("EnrollmentCancelled");
		assertThat(dead.exceptionMessage()).contains("No title for course " + courseId);
		assertThat(dead.replayedAt()).isNull();

		// The cause is fixed (the course title arrived), then the admin replays it
		jdbc.update("INSERT INTO course_info (course_id, title, updated_at) VALUES (?, 'Replayed Course', now())",
				courseId);
		replay(dead).andExpect(status().isOk())
				.andExpect(jsonPath("$.topic").value(EventTopics.ENROLLMENT_EVENTS))
				.andExpect(jsonPath("$.message").value(
						"The message was sent back to eduflow.enrollment.events. Its consumers will process it again."));

		await().atMost(WAIT).until(() -> jdbc.queryForObject(
				"SELECT count(*) FROM notification WHERE course_id = ? AND type = 'ENROLLMENT_CANCELLED'",
				Integer.class, courseId) == 1);
		assertThat(find(event.eventId()).replayedAt()).isNotNull();

		replay(dead).andExpect(status().isConflict())
				.andExpect(jsonPath("$.messageKey").value("event-monitor.error.alreadyReplayed"));
	}

	@Test
	void onlyRecordsOfADeadLetterTopicCanBeReplayed() throws Exception {
		String dlt = EventTopics.dlt(EventTopics.PAYMENT_EVENTS);
		mvc.perform(post("/api/admin/dlt/" + EventTopics.PAYMENT_EVENTS + "/0/0/replay")
				.header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.messageKey").value("event-monitor.error.deadLetterNotFound"));
		mvc.perform(post("/api/admin/dlt/" + dlt + "/0/999999/replay")
				.header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isNotFound());
	}

	@Test
	void onlyAdminsMayBrowseTheDeadLetters() throws Exception {
		mvc.perform(get("/api/admin/dlt").header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isOk());
		mvc.perform(get("/api/admin/dlt").header(HttpHeaders.AUTHORIZATION, tokens.student(STUDENT)))
				.andExpect(status().isForbidden());
	}

	private DeadLetterResponse find(UUID eventId) {
		return deadLetters.list().stream().filter(d -> eventId.toString().equals(d.eventId())).findFirst()
				.orElse(null);
	}

	private ResultActions replay(DeadLetterResponse dead) throws Exception {
		return mvc.perform(post("/api/admin/dlt/" + dead.topic() + "/" + dead.partition() + "/" + dead.offset()
				+ "/replay").header(HttpHeaders.AUTHORIZATION, tokens.admin()));
	}
}
