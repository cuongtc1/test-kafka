package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.EventType;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.enrollment.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Loading the LAZY timeline on purpose (the other side of {@link LazyTimelineTest}): an entity graph or a
 * {@code JOIN FETCH} brings the events with the enrollment, and how Hibernate 7 pages such a query.
 */
@IntegrationTest
class FetchTimelineTest {

	@Autowired
	private EnrollmentRepository enrollments;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private EntityManager entityManager;

	@Test
	void anEntityGraphLoadsTheTimelineWithTheEnrollment() {
		UUID id = withTwoEvents();

		// Same situation as LazyTimelineTest.readingTheTimelineAfterTheTransactionFails, but no exception: the events
		// came in the same SELECT, through a LEFT JOIN
		Enrollment detached = enrollments.findWithEventsById(id).orElseThrow();

		assertThat(detached.getEvents()).extracting(EnrollmentEvent::getType)
				.containsExactly(EventType.ENROLLMENT_REQUESTED, EventType.PAYMENT_COMPLETED);
	}

	@Test
	void aStudentsListComesWithEveryTimelineInOneSelect() {
		UUID student = UUID.randomUUID();
		withTwoEvents(UUID.randomUUID(), student);
		withTwoEvents(UUID.randomUUID(), student);

		// Read outside a transaction: a timeline left LAZY would throw here instead of quietly sending one more SELECT
		// per enrollment (N+1)
		List<Enrollment> detached = enrollments.findWithEventsByStudentIdOrderByCreatedAtDesc(student);

		assertThat(detached).hasSize(2)
				.allSatisfy(enrollment -> assertThat(enrollment.getEvents()).hasSize(2));
	}

	@Test
	void joinFetchDoesTheSameInJpql() {
		UUID id = withTwoEvents();

		Enrollment detached = transaction.execute(status -> entityManager
				.createQuery("SELECT e FROM Enrollment e LEFT JOIN FETCH e.events WHERE e.id = :id", Enrollment.class)
				.setParameter("id", id).getSingleResult());

		assertThat(detached.getEvents()).hasSize(2);
	}

	@Test
	void aPagedCollectionFetchLimitsEnrollmentsNotEventRows() {
		UUID course = UUID.randomUUID();
		UUID first = withTwoEvents(course);
		withTwoEvents(course);

		// The join returns one row per event, so "LIMIT 1" on it would cut the first timeline in half. Hibernate 5 and
		// 6 fetched every row and paged in memory (warning HHH90003004). Hibernate 7 pages the enrollments in a
		// subquery, then joins: "FROM (SELECT ... FROM enrollment ... FETCH FIRST ? ROWS ONLY) LEFT JOIN
		// enrollment_event". The SQL is in the test log.
		List<Enrollment> page = transaction.execute(status -> entityManager.createQuery("""
				SELECT e FROM Enrollment e LEFT JOIN FETCH e.events
				WHERE e.courseId = :course ORDER BY e.createdAt, e.id
				""", Enrollment.class).setParameter("course", course).setMaxResults(1).getResultList());

		assertThat(page).singleElement().satisfies(enrollment -> {
			assertThat(enrollment.getId()).isEqualTo(first);
			assertThat(enrollment.getEvents()).as("the whole timeline, not one row of it").hasSize(2);
		});
	}

	private UUID withTwoEvents() {
		return withTwoEvents(UUID.randomUUID());
	}

	private UUID withTwoEvents(UUID courseId) {
		return withTwoEvents(courseId, UUID.randomUUID());
	}

	private UUID withTwoEvents(UUID courseId, UUID studentId) {
		Enrollment enrollment = enrollments.saveAndFlush(Enrollment.request(courseId, studentId));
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
