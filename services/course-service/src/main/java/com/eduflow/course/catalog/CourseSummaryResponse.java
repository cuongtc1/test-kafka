package com.eduflow.course.catalog;

import com.eduflow.course.domain.Course;
import java.time.LocalDate;
import java.util.UUID;

/**
 * What another screen needs to name a course: "My courses" (SCR05) shows the student's enrollments, which only hold
 * the course id, with these details next to them.
 */
public record CourseSummaryResponse(UUID id, String title, String instructor, LocalDate startsOn, LocalDate endsOn) {

	static CourseSummaryResponse of(Course course) {
		return new CourseSummaryResponse(course.getId(), course.getTitle(), course.getInstructor(),
				course.getStartsOn(), course.getEndsOn());
	}
}
