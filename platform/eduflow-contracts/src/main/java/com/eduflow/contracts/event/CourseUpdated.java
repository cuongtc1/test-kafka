package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * An admin edited a course, or unpublished it ({@code published = false}). Carries the full new state, not a diff, so a
 * consumer never needs the previous event to understand this one.
 */
public record CourseUpdated(UUID courseId, String title, BigDecimal price, int totalSeats, boolean published)
		implements EventPayload {

	public CourseUpdated {
		requireNonNull(courseId, "courseId");
		requireNonNull(title, "title");
		requireNonNull(price, "price");
	}

	@Override
	public String key() {
		return courseId.toString();
	}
}
