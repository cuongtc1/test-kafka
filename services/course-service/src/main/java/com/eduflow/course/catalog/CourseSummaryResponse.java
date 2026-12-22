package com.eduflow.course.catalog;

import com.eduflow.course.domain.Course;
import java.time.LocalDate;
import java.util.UUID;

/**
 * What another screen needs to name a course: "My courses" (SCR05) shows the student's enrollments, which only hold
 * the course id, with these details next to them.
 */
public record CourseSummaryResponse(UUID id, String topicName, String title, String instructor, LocalDate startsOn,
		LocalDate endsOn) {

	/** The topic must be fetched already (no extra SELECT per course). */
	static CourseSummaryResponse of(Course course) {
		return new CourseSummaryResponse(course.getId(), course.getTopic().getName(), course.getTitle(),
				course.getInstructor(), course.getStartsOn(), course.getEndsOn());
	}
}
