package com.eduflow.course.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.course.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * {@code @Version} against a real PostgreSQL, with the race made deterministic: a second transaction takes a seat and
 * commits while the first one still holds the course it read before.
 */
@IntegrationTest
class OptimisticLockingTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TopicRepository topics;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Test
	void theSecondWriterOfAStaleCourseFailsInsteadOfLosingTheFirstUpdate() {
		UUID id = publishedCourse(5);
		var transaction = new TransactionTemplate(transactionManager);
		var otherTransaction = new TransactionTemplate(transactionManager);
		otherTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
			Course mine = courses.findById(id).orElseThrow(); // reads reserved_seats = 0, version = 0

			// Meanwhile another student's transaction takes a seat and commits: reserved_seats = 1, version = 1
			otherTransaction.executeWithoutResult(other -> courses.findById(id).orElseThrow().reserveSeat());

			mine.reserveSeat(); // 0 + 1 = 1, computed from a stale read
			courses.flush(); // UPDATE course SET reserved_seats = 1, version = 1 WHERE id = ? AND version = 0
		})).isInstanceOf(ObjectOptimisticLockingFailureException.class);

		// Without @Version the second UPDATE would also succeed: 2 seats taken, reserved_seats = 1 (a lost update)
		assertThat(jdbc.queryForMap("SELECT reserved_seats, version FROM course WHERE id = ?", id))
				.containsEntry("reserved_seats", 1).containsEntry("version", 1L);
	}

	/** A published course of its own, so other tests sharing the database are not disturbed. */
	private UUID publishedCourse(int seats) {
		return new TransactionTemplate(transactionManager).execute(status -> {
			var course = new Course(topics.findById(PROGRAMMING).orElseThrow(), "Locking " + UUID.randomUUID(),
					"Two writers, one seat.", "Minh Pham", new BigDecimal("1500000"), seats, LocalDate.of(2028, 5, 3),
					LocalDate.of(2028, 6, 14));
			course.publish();
			return courses.save(course).getId();
		});
	}
}
