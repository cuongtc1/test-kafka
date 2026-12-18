package com.eduflow.course.dashboard;

import com.eduflow.course.domain.Course;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 🗄️ The course card of the admin dashboard (SCR07): one native query, every figure in one pass over the table.
 * {@code FILTER} restricts each aggregate to some rows; {@code COALESCE} turns the SUM of no rows (NULL) into 0.
 */
public interface CourseStatsRepository extends Repository<Course, UUID> {

	@Query(nativeQuery = true, value = """
			SELECT count(*) FILTER (WHERE status = 'PUBLISHED') AS published,
				count(*) FILTER (WHERE status = 'DRAFT') AS drafts,
				count(*) FILTER (WHERE status = 'UNPUBLISHED') AS unpublished,
				COALESCE(SUM(reserved_seats) FILTER (WHERE status = 'PUBLISHED'), 0) AS reservedSeats,
				COALESCE(SUM(total_seats) FILTER (WHERE status = 'PUBLISHED'), 0) AS totalSeats
			FROM course
			""")
	CourseStats stats();

	/**
	 * Column aliases map onto the getters by name, ignoring case (PostgreSQL lowercases unquoted aliases):
	 * {@code reservedSeats} works, {@code reserved_seats} would not.
	 */
	interface CourseStats {

		long getPublished();

		long getDrafts();

		long getUnpublished();

		long getReservedSeats();

		long getTotalSeats();
	}
}
