package com.eduflow.enrollment.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.TestTokens;
import com.jayway.jsonpath.JsonPath;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * The SCR09 API against real PostgreSQL. Other tests share the database, so each test filters on its own random course
 * or student.
 */
@IntegrationTest
class EnrollmentAdminApiTest {

	private static final String PATH = "/api/admin/enrollments";
	private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private JdbcTemplate jdbc;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void theTableIsFilteredByCourseAndStatusNewestFirst() throws Exception {
		UUID course = UUID.randomUUID();
		UUID oldest = insert(course, UUID.randomUUID(), "CONFIRMED", null, NOW.minus(3, ChronoUnit.HOURS));
		UUID cancelled = insert(course, UUID.randomUUID(), "CANCELLED", "saga.error.seatUnavailable",
				NOW.minus(2, ChronoUnit.HOURS));
		UUID newest = insert(course, UUID.randomUUID(), "PENDING", null, NOW.minus(1, ChronoUnit.HOURS));

		search("courseId", course.toString()).andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.content[*].id")
						.value(contains(newest.toString(), cancelled.toString(), oldest.toString())));
		search("courseId", course.toString(), "status", "CANCELLED").andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(cancelled.toString()))
				.andExpect(jsonPath("$.content[0].reasonCode").value("saga.error.seatUnavailable"))
				.andExpect(jsonPath("$.content[0].reason").value("All seats of this course are taken."));
	}

	@Test
	void aStudentIsFoundByNameOrEmailAndThePagesAreCounted() throws Exception {
		String tag = UUID.randomUUID().toString().substring(0, 8);
		UUID student = UUID.randomUUID();
		jdbc.update("INSERT INTO student_info (student_id, email, full_name, updated_at) VALUES (?, ?, ?, now())",
				student, "s" + tag + "@eduflow.local", "Quynh " + tag);
		for (int hours = 1; hours <= 3; hours++) {
			insert(UUID.randomUUID(), student, "CONFIRMED", null, NOW.minus(hours, ChronoUnit.HOURS));
		}

		search("student", "QUYNH " + tag.toUpperCase(), "size", "2").andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(2)).andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].studentName").value("Quynh " + tag))
				.andExpect(jsonPath("$.content[0].studentEmail").value("s" + tag + "@eduflow.local"));
		search("student", "s" + tag + "@", "page", "1", "size", "2").andExpect(jsonPath("$.page.number").value(1))
				.andExpect(jsonPath("$.content.length()").value(1));
		// A % typed by the admin is a character, not a wildcard
		search("student", tag + "%").andExpect(jsonPath("$.page.totalElements").value(0));
	}

	@Test
	void theDetailShowsTheTimelineInTheOrderTheEventsOccurred() throws Exception {
		UUID id = insert(UUID.randomUUID(), UUID.randomUUID(), "CANCELLED", "saga.error.cardExpired", NOW);
		// Inserted out of order: the answer of the payment was read before the seat answer
		event(id, "PAYMENT_FAILED", "saga.error.cardExpired", NOW.plusSeconds(3));
		event(id, "ENROLLMENT_REQUESTED", null, NOW);
		event(id, "SEAT_RESERVED", null, NOW.plusSeconds(1));
		event(id, "ENROLLMENT_CANCELLED", "saga.error.cardExpired", NOW.plusSeconds(4));

		String json = mvc.perform(get(PATH + "/" + id).header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.enrollment.status").value("CANCELLED"))
				.andExpect(jsonPath("$.enrollment.studentName").doesNotExist())
				.andReturn().getResponse().getContentAsString();

		List<String> types = JsonPath.read(json, "$.timeline[*].type");
		assertThat(types).containsExactly("ENROLLMENT_REQUESTED", "SEAT_RESERVED", "PAYMENT_FAILED",
				"ENROLLMENT_CANCELLED");
		assertThat(JsonPath.<String>read(json, "$.timeline[2].reason"))
				.isEqualTo("The card used for the payment has expired. The seat was released.");
	}

	@Test
	void anUnknownEnrollmentIsNotFound() throws Exception {
		mvc.perform(get(PATH + "/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("This enrollment does not exist."));
	}

	@Test
	void onlyAdminsMayLookAtEveryEnrollment() throws Exception {
		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.student()))
				.andExpect(status().isForbidden());
		mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
	}

	/** GET with query parameters given as name, value, name, value... */
	private ResultActions search(String... params) throws Exception {
		var request = get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.admin());
		for (int i = 0; i < params.length; i += 2) {
			request.param(params[i], params[i + 1]);
		}
		return mvc.perform(request).andExpect(status().isOk());
	}

	private UUID insert(UUID courseId, UUID studentId, String status, String reasonCode, Instant createdAt) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO enrollment (id, course_id, student_id, status, reason_code, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				""", id, courseId, studentId, status, reasonCode, Timestamp.from(createdAt), Timestamp.from(createdAt));
		return id;
	}

	private void event(UUID enrollmentId, String type, String reasonCode, Instant occurredAt) {
		jdbc.update("""
				INSERT INTO enrollment_event (id, enrollment_id, event_id, event_type, reason_code, occurred_at,
					recorded_at)
				VALUES (gen_random_uuid(), ?, gen_random_uuid(), ?, ?, ?, now())
				""", enrollmentId, type, reasonCode, Timestamp.from(occurredAt));
	}
}
