package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/**
 * End of the saga (failure): the seat was rejected or the payment failed. notification-service tells the student.
 *
 * @param reasonCode
 *            the message key of the cancellation reason, copied from the event that caused it (AGENTS.md Rule 2)
 */
public record EnrollmentCancelled(UUID enrollmentId, UUID courseId, UUID studentId, String reasonCode)
		implements EventPayload {

	public EnrollmentCancelled {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(studentId, "studentId");
		requireNonNull(reasonCode, "reasonCode");
	}

	@Override
	public String key() {
		return enrollmentId.toString();
	}
}
