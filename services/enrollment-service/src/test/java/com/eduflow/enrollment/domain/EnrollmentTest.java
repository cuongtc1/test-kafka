package com.eduflow.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EventType;
import com.eduflow.contracts.event.SeatReserved;
import java.math.BigDecimal;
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

	@Test
	void theTimelineKeepsEachEventWithItsReasonInTheOrderRecorded() {
		Enrollment enrollment = Enrollment.request(UUID.randomUUID(), UUID.randomUUID());
		var reserved = EventEnvelope.of(new SeatReserved(UUID.randomUUID(), enrollment.getCourseId(),
				enrollment.getStudentId(), new BigDecimal("1500000")));
		var cancelled = EventEnvelope.of(new EnrollmentCancelled(UUID.randomUUID(), enrollment.getCourseId(),
				enrollment.getStudentId(), "saga.error.cardExpired"));

		enrollment.record(reserved);
		enrollment.record(cancelled);

		assertThat(enrollment.getEvents()).extracting(EnrollmentEvent::getType)
				.containsExactly(EventType.SEAT_RESERVED, EventType.ENROLLMENT_CANCELLED);
		assertThat(enrollment.getEvents()).extracting(EnrollmentEvent::getReasonCode).containsExactly(null,
				"saga.error.cardExpired");
		EnrollmentEvent first = enrollment.getEvents().getFirst();
		assertThat(first.getEventId()).isEqualTo(reserved.eventId());
		assertThat(first.getOccurredAt()).isEqualTo(reserved.occurredAt());
		assertThat(first.getEnrollment()).isSameAs(enrollment);
		assertThat(first.getRecordedAt()).as("set by Hibernate on insert").isNull();
		assertThatThrownBy(() -> enrollment.getEvents().clear()).as("read-only: record() is the only way in")
				.isInstanceOf(UnsupportedOperationException.class);
	}
}
