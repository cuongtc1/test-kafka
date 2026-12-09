package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/** End of the saga (success): seat reserved and payment completed. notification-service tells the student. */
public record EnrollmentConfirmed(UUID enrollmentId, UUID courseId, UUID studentId) implements EventPayload {

	public EnrollmentConfirmed {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(studentId, "studentId");
	}

	@Override
	public String key() {
		return enrollmentId.toString();
	}
}
