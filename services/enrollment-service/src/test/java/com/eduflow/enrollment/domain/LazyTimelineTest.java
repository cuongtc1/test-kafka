package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.EventType;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.enrollment.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * How the {@code @OneToMany} timeline is saved and loaded: inserted through the cascade, read lazily, and only while
 * the session that loaded the enrollment is still open.
 */
@IntegrationTest
class LazyTimelineTest {

	@Autowired
	private EnrollmentRepository enrollments;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Test
	void eventsAddedToTheListAreInsertedWithTheEnrollment() {
		UUID id = withTwoEvents();

		int saved = transaction.execute(status -> enrollments.findById(id).orElseThrow().getEvents().size());

		assertThat(saved).isEqualTo(2);
	}

	@Test
	void theTimelineIsLoadedOnFirstAccessInsideTheTransaction() {
		UUID id = withTwoEvents();

		transaction.executeWithoutResult(status -> {
			Enrollment enrollment = enrollments.findById(id).orElseThrow();
			assertThat(entityManagerFactory.getPersistenceUnitUtil().isLoaded(enrollment, "events"))
					.as("not loaded with the enrollment").isFalse();

			// The first read runs a second SELECT on enrollment_event, ordered by @OrderBy
			assertThat(enrollment.getEvents()).extracting(EnrollmentEvent::getType)
					.containsExactly(EventType.ENROLLMENT_REQUESTED, EventType.PAYMENT_COMPLETED);
			assertThat(enrollment.getEvents().getFirst().getRecordedAt()).as("set on insert").isNotNull();
		});
	}

	@Test
	void readingTheTimelineAfterTheTransactionFails() {
		UUID id = withTwoEvents();

		// findById runs in the repository's own transaction; the session closes when it returns (open-in-view is off)
		Enrollment detached = enrollments.findById(id).orElseThrow();

		assertThatThrownBy(() -> detached.getEvents().size()).isInstanceOf(LazyInitializationException.class)
				.hasMessageContaining("Enrollment.events");
	}

	/**
	 * Saves an enrollment, then adds two events to it in a second transaction: no save() there, the managed enrollment
	 * is flushed at commit and the cascade inserts the new events.
	 */
	private UUID withTwoEvents() {
		Enrollment enrollment = Enrollment.request(UUID.randomUUID(), UUID.randomUUID());
		enrollments.saveAndFlush(enrollment); // the id is needed in the events' payloads
		return transaction.execute(status -> {
			Enrollment managed = enrollments.findById(enrollment.getId()).orElseThrow();
			managed.record(EventEnvelope
					.of(new EnrollmentRequested(managed.getId(), managed.getCourseId(), managed.getStudentId())));
			managed.record(
					EventEnvelope.of(new PaymentCompleted(managed.getId(), UUID.randomUUID(), new BigDecimal("1"))));
			return managed.getId();
		});
	}
}
