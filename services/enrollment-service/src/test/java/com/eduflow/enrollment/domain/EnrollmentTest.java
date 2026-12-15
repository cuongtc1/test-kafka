package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

	@Test
	void aPendingEnrollmentIsConfirmedOnce() {
		Enrollment enrollment = Enrollment.request(UUID.randomUUID(), UUID.randomUUID());

		enrollment.confirm();

		assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
		assertThat(enrollment.getReasonCode()).isNull();
		assertThatThrownBy(enrollment::confirm).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> enrollment.cancel("saga.error.cardExpired"))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("already CONFIRMED");
	}

	@Test
	void aPendingEnrollmentIsCancelledWithItsReason() {
		Enrollment enrollment = Enrollment.request(UUID.randomUUID(), UUID.randomUUID());

		enrollment.cancel("saga.error.seatUnavailable");

		assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.CANCELLED);
		assertThat(enrollment.getReasonCode()).isEqualTo("saga.error.seatUnavailable");
		assertThatThrownBy(enrollment::confirm).isInstanceOf(IllegalStateException.class);
	}
}
