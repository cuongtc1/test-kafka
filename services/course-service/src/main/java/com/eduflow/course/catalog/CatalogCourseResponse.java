package com.eduflow.course.catalog;

import com.eduflow.course.domain.Course;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A course card in the catalog (SCR03). No description: the list stays small; the detail has it. */
public record CatalogCourseResponse(UUID id, UUID topicId, String topicName, String title, String instructor,
		BigDecimal price, int totalSeats, int seatsLeft, LocalDate startsOn, LocalDate endsOn) {

	/** Inside the transaction, with the topic already fetched (no extra SELECT). */
	static CatalogCourseResponse of(Course course) {
		return new CatalogCourseResponse(course.getId(), course.getTopic().getId(), course.getTopic().getName(),
				course.getTitle(), course.getInstructor(), course.getPrice(), course.getTotalSeats(),
				course.getSeatsLeft(), course.getStartsOn(), course.getEndsOn());
	}
}
