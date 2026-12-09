package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/** Saga step 1: a student clicked "Enroll"; the enrollment is saved as {@code PENDING}. course-service reacts. */
public record EnrollmentRequested(UUID enrollmentId, UUID courseId, UUID studentId) implements EventPayload {

	public EnrollmentRequested {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(studentId, "studentId");
	}

	@Override
	public String key() {
		return enrollmentId.toString();
	}
}
