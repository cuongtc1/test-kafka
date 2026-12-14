package com.eduflow.enrollment.enroll;

import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.time.Instant;
import java.util.UUID;

/** An enrollment as the student sees it. */
public record EnrollmentResponse(UUID id, UUID courseId, EnrollmentStatus status, String reasonCode,
		Instant createdAt) {

	static EnrollmentResponse of(Enrollment enrollment) {
		return new EnrollmentResponse(enrollment.getId(), enrollment.getCourseId(), enrollment.getStatus(),
				enrollment.getReasonCode(), enrollment.getCreatedAt());
	}
}
