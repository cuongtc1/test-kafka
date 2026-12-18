package com.eduflow.enrollment.admin;

import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * One row of the enrollment table (SCR09). The course title comes from course-service, read by the page; the student's
 * name and email from the local copy, {@code null} for a student this service has not heard of.
 */
public record AdminEnrollmentResponse(UUID id, UUID courseId, UUID studentId, String studentName, String studentEmail,
		EnrollmentStatus status, String reasonCode, String reason, Instant createdAt, Instant updatedAt) {
}
