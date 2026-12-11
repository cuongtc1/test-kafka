package com.eduflow.course.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.course.IntegrationTest;
import com.eduflow.course.admin.CourseAdminService;
import com.eduflow.course.admin.CourseRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * What the persistence context does, made visible. {@link JdbcTemplate} runs plain SQL on the same connection, so it
 * sees exactly what Hibernate has sent to PostgreSQL so far, and nothing more.
 */
@IntegrationTest
class PersistenceContextTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TopicRepository topics;

	@Autowired
	private CourseAdminService admin;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void oneTransactionHoldsOneObjectPerRow() {
		UUID id = newCourse("Identity Map");

		transaction.executeWithoutResult(status -> {
			Course first = courses.findById(id).orElseThrow(); // SELECT
			Course second = courses.findById(id).orElseThrow(); // no SELECT: found in the persistence context

			assertThat(second).isSameAs(first);
		});
	}

	@Test
	void changesWaitInMemoryUntilTheFlush() {
		UUID id = newCourse("Write Behind");

		transaction.executeWithoutResult(status -> {
			Course course = courses.findById(id).orElseThrow();
			course.publish();

			// Changed in memory only: no UPDATE sent yet
			assertThat(statusInDatabase(id)).isEqualTo("DRAFT");

			courses.flush(); // dirty checking: compare with the snapshot taken at load, send UPDATE for the difference
			assertThat(statusInDatabase(id)).isEqualTo("PUBLISHED");

			status.setRollbackOnly(); // flushed is not committed: the rollback still undoes it
		});

		assertThat(statusInDatabase(id)).isEqualTo("DRAFT");
	}

	@Test
	void theServiceUpdatesWithoutCallingSave() {
		UUID id = newCourse("Before");

		admin.update(id, new CourseRequest(PROGRAMMING, "After", "Readable code.", "Minh Pham",
				new BigDecimal("1000000"), 12, LocalDate.of(2027, 5, 3), LocalDate.of(2027, 6, 14)));

		assertThat(jdbc.queryForObject("SELECT title FROM course WHERE id = ?", String.class, id)).isEqualTo("After");
	}

	private UUID newCourse(String title) {
		return courses.saveAndFlush(new Course(topics.getReferenceById(PROGRAMMING), title, "Readable code.",
				"Minh Pham", new BigDecimal("1000000"), 12, LocalDate.of(2027, 5, 3), LocalDate.of(2027, 6, 14)))
				.getId();
	}

	private String statusInDatabase(UUID id) {
		return jdbc.queryForObject("SELECT status FROM course WHERE id = ?", String.class, id);
	}
}
