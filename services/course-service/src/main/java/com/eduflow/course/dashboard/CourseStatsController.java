package com.eduflow.course.dashboard;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The course figures of the admin dashboard (SCR07). Too small for a service class: the controller asks the
 * repository itself.
 */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class CourseStatsController {

	private final CourseStatsRepository courses;

	public CourseStatsController(CourseStatsRepository courses) {
		this.courses = courses;
	}

	/** @return seats are counted over published courses only: those students can enroll in */
	@GetMapping("/api/admin/dashboard/courses")
	@Transactional(readOnly = true)
	public CourseStatsResponse stats() {
		CourseStatsRepository.CourseStats stats = courses.stats();
		return new CourseStatsResponse(stats.getPublished(), stats.getDrafts(), stats.getUnpublished(),
				stats.getReservedSeats(), stats.getTotalSeats());
	}

	public record CourseStatsResponse(long published, long drafts, long unpublished, long reservedSeats,
			long totalSeats) {
	}
}
