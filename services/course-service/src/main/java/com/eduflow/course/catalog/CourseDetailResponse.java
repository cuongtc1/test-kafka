package com.eduflow.course.catalog;

import com.eduflow.course.domain.Course;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** One course as a student sees it (SCR04). Reserved seats and audit dates stay on the admin side. */
public record CourseDetailResponse(UUID id, UUID topicId, String topicName, String title, String description,
		String instructor, BigDecimal price, int totalSeats, int seatsLeft, LocalDate startsOn, LocalDate endsOn) {

	static CourseDetailResponse of(Course course) {
		return new CourseDetailResponse(course.getId(), course.getTopic().getId(), course.getTopic().getName(),
				course.getTitle(), course.getDescription(), course.getInstructor(), course.getPrice(),
				course.getTotalSeats(), course.getSeatsLeft(), course.getStartsOn(), course.getEndsOn());
	}
}
