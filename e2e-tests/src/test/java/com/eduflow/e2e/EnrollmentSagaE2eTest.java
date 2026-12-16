package com.eduflow.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The enrollment saga across the four real services: REST in, Kafka between them, every database checked at the end.
 *
 * <pre>
 * POST /api/enrollments → EnrollmentRequested → course: SeatReserved / SeatRejected
 *   → payment: PaymentCompleted / PaymentFailed → enrollment: CONFIRMED / CANCELLED (+ course releases the seat)
 * </pre>
 *
 * The enrollment status is read from enrollment_db (no API shows it before step 5.6), seats from the public course
 * detail. The service logs are in {@code target/e2e-logs}.
 */
class EnrollmentSagaE2eTest {

	private static final Duration SAGA_TIMEOUT = Duration.ofSeconds(60);

	private static EduflowStack stack;
	private static EduflowApi api;
	private static String admin;

	@BeforeAll
	static void startTheBackEnd() throws Exception {
		stack = EduflowStack.start();
		api = new EduflowApi(stack);
		admin = api.admin();
	}

	@AfterAll
	static void stopTheBackEnd() throws Exception {
		if (stack != null) {
			stack.close();
		}
	}

	@Test
	void aPaidEnrollmentIsConfirmedAndKeepsItsSeat() throws Exception {
		api.failureRate(admin, "0");
		UUID course = api.publishedCourse(admin, 2);

		UUID enrollment = api.enroll(api.newStudent(), course);

		assertThat(awaitOutcome(enrollment)).isEqualTo(new Outcome("CONFIRMED", null));
		awaitPublished("EnrollmentConfirmed", enrollment);
		assertThat(api.seatsLeft(admin, course)).isOne();
	}

	@Test
	void aFailedPaymentCancelsTheEnrollmentAndReleasesTheSeat() throws Exception {
		api.failureRate(admin, "1");
		UUID course = api.publishedCourse(admin, 2);

		UUID enrollment = api.enroll(api.newStudent(), course);

		Outcome outcome = awaitOutcome(enrollment);
		assertThat(outcome.status()).isEqualTo("CANCELLED");
		assertThat(outcome.reasonCode()).isIn("saga.error.paymentDeclined", "saga.error.insufficientFunds",
				"saga.error.cardExpired");
		awaitPublished("EnrollmentCancelled", enrollment);
		// The compensation runs in course-service, in parallel with the cancellation: wait for it too
		await().atMost(SAGA_TIMEOUT).until(() -> api.seatsLeft(admin, course) == 2);
	}

	@Test
	void aFullCourseCancelsTheNextEnrollment() throws Exception {
		api.failureRate(admin, "0");
		UUID course = api.publishedCourse(admin, 1);
		UUID first = api.enroll(api.newStudent(), course);
		assertThat(awaitOutcome(first).status()).isEqualTo("CONFIRMED");

		UUID second = api.enroll(api.newStudent(), course);

		assertThat(awaitOutcome(second)).isEqualTo(new Outcome("CANCELLED", "saga.error.seatUnavailable"));
		awaitPublished("EnrollmentCancelled", second);
		assertThat(api.seatsLeft(admin, course)).isZero();
	}

	@Test
	void fiveStudentsRacingForTheLastSeatEndWithOneConfirmed() throws Exception {
		api.failureRate(admin, "0");
		UUID course = api.publishedCourse(admin, 1);
		List<String> students = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			students.add(api.newStudent());
		}

		List<UUID> enrollments = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(students.size())) {
			List<Future<UUID>> requests = new ArrayList<>();
			for (String student : students) {
				requests.add(executor.submit((Callable<UUID>) () -> api.enroll(student, course)));
			}
			for (Future<UUID> request : requests) {
				enrollments.add(request.get());
			}
		}

		List<Outcome> outcomes = new ArrayList<>();
		for (UUID enrollment : enrollments) {
			outcomes.add(awaitOutcome(enrollment));
		}
		assertThat(outcomes).containsOnlyOnce(new Outcome("CONFIRMED", null))
				.filteredOn(outcome -> outcome.status().equals("CANCELLED")).hasSize(4)
				.allMatch(outcome -> outcome.reasonCode().equals("saga.error.seatUnavailable"));
		assertThat(api.seatsLeft(admin, course)).isZero();
	}

	/** Where an enrollment ended. */
	record Outcome(String status, String reasonCode) {
	}

	/** Waits until the saga has ended the enrollment, then returns how. */
	private Outcome awaitOutcome(UUID enrollment) {
		return await().atMost(SAGA_TIMEOUT).until(() -> outcome(enrollment),
				outcome -> !outcome.status().equals("PENDING"));
	}

	/** Waits until the outbox relay has sent the outcome event to Kafka (published_at is set after the broker ack). */
	private void awaitPublished(String eventType, UUID enrollment) {
		await().atMost(SAGA_TIMEOUT).until(() -> query("""
				SELECT count(*) FROM outbox_event
				WHERE event_type = ? AND message_key = ? AND published_at IS NOT NULL
				""", rows -> rows.getInt(1) == 1, eventType, enrollment.toString()));
	}

	private Outcome outcome(UUID enrollment) throws SQLException {
		return query("SELECT status, reason_code FROM enrollment WHERE id = ?::uuid",
				rows -> new Outcome(rows.getString("status"), rows.getString("reason_code")), enrollment.toString());
	}

	private <T> T query(String sql, RowReader<T> reader, String... parameters) throws SQLException {
		try (var connection = stack.database("enrollment_db");
				var statement = connection.prepareStatement(sql)) {
			for (int i = 0; i < parameters.length; i++) {
				statement.setString(i + 1, parameters[i]);
			}
			try (ResultSet rows = statement.executeQuery()) {
				assertThat(rows.next()).as("a row for %s", sql).isTrue();
				return reader.read(rows);
			}
		}
	}

	@FunctionalInterface
	private interface RowReader<T> {
		T read(ResultSet rows) throws SQLException;
	}
}
