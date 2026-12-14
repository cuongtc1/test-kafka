package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.enrollment.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/** The partial unique index of V1, straight in SQL: the last line of defence against duplicate enrollments. */
@IntegrationTest
class ActiveEnrollmentIndexTest {

	private static final String INSERT = """
			INSERT INTO enrollment (id, course_id, student_id, status, created_at, updated_at)
			VALUES (gen_random_uuid(), ?, ?, ?, now(), now())
			""";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aStudentHasAtMostOneActiveEnrollmentPerCourse() {
		UUID course = UUID.randomUUID();
		UUID student = UUID.randomUUID();
		jdbc.update(INSERT, course, student, "PENDING");

		assertThatThrownBy(() -> jdbc.update(INSERT, course, student, "CONFIRMED"))
				.isInstanceOf(DuplicateKeyException.class).hasMessageContaining("uq_enrollment_active");
	}

	@Test
	void cancelledEnrollmentsDoNotCount() {
		UUID course = UUID.randomUUID();
		UUID student = UUID.randomUUID();
		jdbc.update(INSERT, course, student, "CANCELLED");
		jdbc.update(INSERT, course, student, "CANCELLED");

		assertThatNoException().isThrownBy(() -> jdbc.update(INSERT, course, student, "PENDING"));
		assertThatNoException().as("another student").isThrownBy(
				() -> jdbc.update(INSERT, course, UUID.randomUUID(), "PENDING"));
	}
}
