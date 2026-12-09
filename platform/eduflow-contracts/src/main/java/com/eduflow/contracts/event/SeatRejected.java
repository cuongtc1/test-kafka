package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/**
 * Saga step 2 (failure): no seat could be reserved. enrollment-service cancels the enrollment.
 *
 * @param reasonCode
 *            a message key such as {@code saga.error.seatUnavailable}, never a text (AGENTS.md Rule 2)
 */
public record SeatRejected(UUID enrollmentId, UUID courseId, String reasonCode) implements EventPayload {

	public SeatRejected {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(reasonCode, "reasonCode");
	}

	/** Course topic: keyed by course, so all seat changes of one course stay in order. */
	@Override
	public String key() {
		return courseId.toString();
	}
}
