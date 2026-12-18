package com.eduflow.enrollment.admin;

import com.eduflow.contracts.event.EventType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One enrollment and its event timeline, oldest first (SCR09 detail panel). */
public record EnrollmentDetailResponse(AdminEnrollmentResponse enrollment, List<TimelineEntry> timeline) {

	/**
	 * One saga event. {@code eventId} is {@code null} for the steps rebuilt from enrollments older than the timeline
	 * (step 7.2a); {@code recordedAt} minus {@code occurredAt} is the time the event spent on its way.
	 */
	public record TimelineEntry(UUID eventId, EventType type, String reasonCode, String reason, Instant occurredAt,
			Instant recordedAt) {
	}
}
