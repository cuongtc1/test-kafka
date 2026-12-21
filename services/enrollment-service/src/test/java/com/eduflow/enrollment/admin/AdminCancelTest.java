package com.eduflow.enrollment.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.TestTokens;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import com.eduflow.enrollment.outcome.SagaOutcomeListener;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** An admin cancels from outside the saga: the events it publishes, the answers that come too late, and the race. */
@IntegrationTest
class AdminCancelTest {

	private static final BigDecimal PRICE = new BigDecimal("1500000");
	private static final String BY_ADMIN = "saga.error.cancelledByAdmin";

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private EnrollmentRepository enrollments;

	@Autowired
	private AdminCancelService cancellations;

	@Autowired
	private SagaOutcomeListener listener;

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
	void aPendingEnrollmentIsCancelledOnceAndPublished() throws Exception {
		UUID id = pending().getId();

		cancel(id, tokens.admin()).andExpect(status().isNoContent());
		cancel(id, tokens.admin()).andExpect(status().isConflict()).andExpect(jsonPath("$.message")
				.value("This enrollment is no longer being processed, so it cannot be cancelled."));

		assertThat(statusOf(id)).isEqualTo("CANCELLED");
		assertThat(outcomes(id)).containsExactly("EnrollmentCancelled");
		assertThat(jdbc.queryForList("SELECT reason_code FROM enrollment_event WHERE enrollment_id = ?", String.class,
				id)).containsExactly(BY_ADMIN);
	}

	@Test
	void onlyAdminsMayCancelAndOnlyAnExistingEnrollment() throws Exception {
		UUID id = pending().getId();

		cancel(id, tokens.student()).andExpect(status().isForbidden());
		cancel(UUID.randomUUID(), tokens.admin()).andExpect(status().isNotFound());

		assertThat(statusOf(id)).isEqualTo("PENDING");
	}

	@Test
	void answersThatArriveTooLateAreRecordedAndIgnored() {
		Enrollment paid = pending();
		Enrollment declined = pending();
		cancellations.cancel(paid.getId());
		cancellations.cancel(declined.getId());

		listener.onCourseEvent(EventEnvelope
				.of(new SeatReserved(paid.getId(), paid.getCourseId(), paid.getStudentId(), PRICE)));
		listener.onPaymentEvent(EventEnvelope.of(new PaymentCompleted(paid.getId(), UUID.randomUUID(), PRICE)));
		listener.onPaymentEvent(EventEnvelope
				.of(new PaymentFailed(declined.getId(), declined.getCourseId(), "saga.error.cardExpired")));

		assertThat(statusOf(paid.getId())).isEqualTo("CANCELLED");
		assertThat(outcomes(paid.getId())).as("no second outcome").containsExactly("EnrollmentCancelled");
		assertThat(timeline(paid.getId())).containsExactlyInAnyOrder("ENROLLMENT_CANCELLED", "SEAT_RESERVED",
				"PAYMENT_COMPLETED");
		assertThat(outcomes(declined.getId())).containsExactly("EnrollmentCancelled");
		assertThat(jdbc.queryForObject("SELECT reason_code FROM enrollment WHERE id = ?", String.class,
				declined.getId())).as("the first reason stays").isEqualTo(BY_ADMIN);
	}

	@Test
	void anAdminAndAPaymentAtTheSameMomentLeaveOneOutcome() throws Exception {
		for (int round = 0; round < 20; round++) {
			UUID id = pending().getId();
			var payment = EventEnvelope.of(new PaymentCompleted(id, UUID.randomUUID(), PRICE));
			var start = new CountDownLatch(1);
			try (var executor = Executors.newFixedThreadPool(2)) {
				var admin = executor.submit(() -> {
					start.await();
					try {
						cancellations.cancel(id);
					}
					catch (BusinessException e) {
						// the payment was first: the admin gets a 409
					}
					return null;
				});
				var saga = executor.submit(() -> {
					start.await();
					listener.onPaymentEvent(payment); // never throws: confirmed, or too late
					return null;
				});
				start.countDown();
				admin.get();
				saga.get();
			}

			String expected = "CONFIRMED".equals(statusOf(id)) ? "EnrollmentConfirmed" : "EnrollmentCancelled";
			assertThat(outcomes(id)).as("round %d", round).containsExactly(expected);
		}
	}

	private Enrollment pending() {
		return enrollments.saveAndFlush(Enrollment.request(UUID.randomUUID(), UUID.randomUUID()));
	}

	private ResultActions cancel(UUID id, String token) throws Exception {
		return mvc.perform(
				post("/api/admin/enrollments/" + id + "/cancel").header(HttpHeaders.AUTHORIZATION, token));
	}

	private String statusOf(UUID id) {
		return jdbc.queryForObject("SELECT status FROM enrollment WHERE id = ?", String.class, id);
	}

	private List<String> timeline(UUID id) {
		return jdbc.queryForList("SELECT event_type FROM enrollment_event WHERE enrollment_id = ?", String.class, id);
	}

	private List<String> outcomes(UUID id) {
		return jdbc.queryForList("SELECT event_type FROM outbox_event WHERE envelope -> 'payload' ->> 'enrollmentId' = ?",
				String.class, id.toString());
	}
}
