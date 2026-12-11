package com.eduflow.course.admin;

import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A course as the admin screen (SCR08) sees it: every field, whatever the status. */
public record CourseAdminResponse(UUID id, UUID topicId, String topicName, String title, String description,
		String instructor, BigDecimal price, int totalSeats, int reservedSeats, int seatsLeft, LocalDate startsOn,
		LocalDate endsOn, CourseStatus status, Instant createdAt, Instant updatedAt) {

	/**
	 * Must run inside the transaction: {@code getTopic().getName()} loads the LAZY topic, which needs an open
	 * persistence context ({@code open-in-view: false}).
	 */
	static CourseAdminResponse of(Course course) {
		return new CourseAdminResponse(course.getId(), course.getTopic().getId(), course.getTopic().getName(),
				course.getTitle(), course.getDescription(), course.getInstructor(), course.getPrice(),
				course.getTotalSeats(), course.getReservedSeats(), course.getSeatsLeft(), course.getStartsOn(),
				course.getEndsOn(), course.getStatus(), course.getCreatedAt(), course.getUpdatedAt());
	}
}
