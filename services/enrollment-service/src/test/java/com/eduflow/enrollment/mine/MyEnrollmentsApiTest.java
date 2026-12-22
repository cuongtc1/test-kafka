package com.eduflow.enrollment.mine;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.TestTokens;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

/** GET /api/enrollments/mine through the real security chain. Each test uses its own student. */
@IntegrationTest
class MyEnrollmentsApiTest {

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private EnrollmentRepository enrollments;

	@Autowired
	private TransactionTemplate transaction;

	private MockMvc mvc;
	private TestTokens tokens;
	private UUID student;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
		student = UUID.randomUUID();
	}

	@Test
	void aStudentSeesOnlyTheirOwnEnrollmentsNewestFirstWithTheReasonAsText() throws Exception {
		UUID kafka = UUID.randomUUID();
		UUID design = UUID.randomUUID();
		save(Enrollment.request(kafka, student), "saga.error.seatUnavailable");
		save(Enrollment.request(design, student), null);
		save(Enrollment.request(kafka, UUID.randomUUID()), null); // someone else's

		mvc.perform(get("/api/enrollments/mine").header(HttpHeaders.AUTHORIZATION, tokens.student(student)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].courseId").value(design.toString()))
				.andExpect(jsonPath("$[0].status").value("PENDING"))
				.andExpect(jsonPath("$[0].reason").doesNotExist())
				.andExpect(jsonPath("$[1].courseId").value(kafka.toString()))
				.andExpect(jsonPath("$[1].status").value("CANCELLED"))
				.andExpect(jsonPath("$[1].reasonCode").value("saga.error.seatUnavailable"))
				.andExpect(jsonPath("$[1].reason").value("All seats of this course are taken."))
				.andExpect(jsonPath("$[1].updatedAt").isNotEmpty());
	}

	@Test
	void theCourseDetailAsksForOneCourse() throws Exception {
		UUID kafka = UUID.randomUUID();
		save(Enrollment.request(kafka, student), "saga.error.cardExpired");
		save(Enrollment.request(kafka, student), null); // tried again after the cancellation
		save(Enrollment.request(UUID.randomUUID(), student), null);

		mvc.perform(get("/api/enrollments/mine").param("courseId", kafka.toString())
				.header(HttpHeaders.AUTHORIZATION, tokens.student(student)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].status").value("PENDING"))
				.andExpect(jsonPath("$[1].reason")
						.value("The card used for the payment has expired. The seat was released."));
	}

	@Test
	void eachEnrollmentTellsHowFarItsSagaGot() throws Exception {
		Enrollment enrollment = enrollments.saveAndFlush(Enrollment.request(UUID.randomUUID(), student));
		UUID id = enrollment.getId();
		transaction.executeWithoutResult(status -> {
			Enrollment managed = enrollments.findById(id).orElseThrow();
			managed.record(EventEnvelope.of(new EnrollmentRequested(id, managed.getCourseId(), student)));
			managed.record(EventEnvelope.of(new PaymentCompleted(id, UUID.randomUUID(), BigDecimal.ONE)));
		});
		save(Enrollment.request(UUID.randomUUID(), student), null);

		mvc.perform(get("/api/enrollments/mine").header(HttpHeaders.AUTHORIZATION, tokens.student(student)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].steps").isEmpty())
				.andExpect(jsonPath("$[1].steps.length()").value(2))
				.andExpect(jsonPath("$[1].steps[0].type").value("ENROLLMENT_REQUESTED"))
				.andExpect(jsonPath("$[1].steps[1].type").value("PAYMENT_COMPLETED"))
				.andExpect(jsonPath("$[1].steps[1].occurredAt").isNotEmpty());
	}

	@Test
	void onlyStudentsHaveEnrollments() throws Exception {
		mvc.perform(get("/api/enrollments/mine")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/enrollments/mine").header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isForbidden());
	}

	/** Saves the enrollment, cancelled with {@code reason} when one is given. */
	private void save(Enrollment enrollment, String reason) {
		if (reason != null) {
			enrollment.cancel(reason);
		}
		enrollments.saveAndFlush(enrollment);
	}
}
