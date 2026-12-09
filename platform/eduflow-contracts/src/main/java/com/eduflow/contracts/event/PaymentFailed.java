package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/**
 * Saga step 3 (failure): the simulated payment was declined. course-service releases the seat (compensation) and
 * enrollment-service cancels the enrollment.
 *
 * @param courseId
 *            lets course-service find the seat to release without asking another service
 * @param reasonCode
 *            a message key such as {@code saga.error.paymentDeclined}, never a text (AGENTS.md Rule 2)
 */
public record PaymentFailed(UUID enrollmentId, UUID courseId, String reasonCode) implements EventPayload {

	public PaymentFailed {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(reasonCode, "reasonCode");
	}

	@Override
	public String key() {
		return enrollmentId.toString();
	}
}
