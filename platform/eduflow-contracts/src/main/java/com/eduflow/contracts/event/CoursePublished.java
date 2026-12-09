package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.math.BigDecimal;
import java.util.UUID;

/** An admin published a course: students can now find it in the catalog and enroll. */
public record CoursePublished(UUID courseId, String title, BigDecimal price, int totalSeats) implements EventPayload {

	public CoursePublished {
		requireNonNull(courseId, "courseId");
		requireNonNull(title, "title");
		requireNonNull(price, "price");
	}

	@Override
	public String key() {
		return courseId.toString();
	}
}
