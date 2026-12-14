package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class EnrollmentTest {

	@Test
	void aNewRequestIsPendingWithoutReason() {
		UUID course = UUID.randomUUID();
		UUID student = UUID.randomUUID();

		Enrollment enrollment = Enrollment.request(course, student);

		assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.PENDING);
		assertThat(enrollment.getCourseId()).isEqualTo(course);
		assertThat(enrollment.getStudentId()).isEqualTo(student);
		assertThat(enrollment.getReasonCode()).isNull();
		assertThat(enrollment.getId()).as("generated when saved").isNull();
	}
}
