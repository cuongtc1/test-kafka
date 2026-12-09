package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Saga step 2 (success): course-service held one seat for the enrollment. payment-service charges {@code price};
 * enrollment-service records the progress.
 */
public record SeatReserved(UUID enrollmentId, UUID courseId, UUID studentId, BigDecimal price)
		implements EventPayload {

	public SeatReserved {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(courseId, "courseId");
		requireNonNull(studentId, "studentId");
		requireNonNull(price, "price");
	}

	/** Course topic: keyed by course, so all seat changes of one course stay in order. */
	@Override
	public String key() {
		return courseId.toString();
	}
}
