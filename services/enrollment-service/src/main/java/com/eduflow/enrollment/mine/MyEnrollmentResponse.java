package com.eduflow.enrollment.mine;

import com.eduflow.contracts.event.EventType;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One enrollment in "My courses" (SCR05) or on the course detail (SCR04).
 *
 * @param reasonCode
 *            why it was cancelled, as a message key; {@code null} unless CANCELLED
 * @param reason
 *            the text of {@code reasonCode}, ready to show (the frontend never rewrites backend messages)
 * @param updatedAt
 *            when the status last changed: for a CONFIRMED or CANCELLED enrollment, when the saga ended
 * @param steps
 *            the saga events so far, oldest first: how far the enrollment got. Enrollments older than the timeline
 *            (step 7.2a) only have the request and the outcome
 */
public record MyEnrollmentResponse(UUID id, UUID courseId, EnrollmentStatus status, String reasonCode, String reason,
		Instant createdAt, Instant updatedAt, List<Step> steps) {

	/** One saga event, without the technical details an admin sees in SCR09. */
	public record Step(EventType type, Instant occurredAt) {
	}
}
