package com.eduflow.enrollment.dashboard;

import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 🗄️ The dashboard's read queries, next to the feature that uses them. A {@link Repository} (not a JpaRepository):
 * no save or delete, only the queries declared here.
 *
 * <p>
 * The first two are <em>native SQL</em>: PostgreSQL's own dialect, sent as written, results mapped onto interface
 * projections (Spring Data implements {@link EnrollmentCounts} and {@link DailyCounts} from the column aliases). JPQL
 * talks about entities and only knows what every database shares, so it has no {@code COUNT(*) FILTER (WHERE ...)},
 * no {@code generate_series}, no {@code AT TIME ZONE}. When a query is a report rather than "load these entities",
 * native SQL is the MyBatis way of working, inside JPA. The price: no check against the entities at startup (a typo
 * fails at the first call: hence the tests), and the SQL is tied to PostgreSQL.
 *
 * <p>
 * Inside native SQL, {@code ::date} would be read as a named parameter {@code :date}: write {@code CAST(x AS date)}.
 */
public interface DashboardRepository extends Repository<Enrollment, UUID> {

	/** One pass over the period's rows, every status counted at once with FILTER (instead of four queries). */
	@Query(nativeQuery = true, value = """
			SELECT count(*) AS total,
				count(*) FILTER (WHERE status = 'CONFIRMED') AS confirmed,
				count(*) FILTER (WHERE status = 'CANCELLED') AS cancelled,
				count(*) FILTER (WHERE status = 'PENDING') AS pending
			FROM enrollment
			WHERE created_at >= :from
			""")
	EnrollmentCounts countSince(@Param("from") Instant from);

	/**
	 * One row per calendar day in the admin's time zone, days without enrollments included: {@code generate_series}
	 * makes the list of days, the LEFT JOIN keeps the empty ones (their counts are 0).
	 */
	@Query(nativeQuery = true, value = """
			SELECT d.day AS day,
				count(e.id) FILTER (WHERE e.status = 'CONFIRMED') AS confirmed,
				count(e.id) FILTER (WHERE e.status = 'CANCELLED') AS cancelled,
				count(e.id) FILTER (WHERE e.status = 'PENDING') AS pending
			FROM (SELECT CAST(g AS date) AS day
				FROM generate_series(CAST(:firstDay AS date), CAST(:lastDay AS date), interval '1 day') AS g) AS d
			LEFT JOIN enrollment e
				ON e.created_at >= :from
				AND CAST(e.created_at AT TIME ZONE :zone AS date) = d.day
			GROUP BY d.day
			ORDER BY d.day
			""")
	List<DailyCounts> countPerDay(@Param("firstDay") LocalDate firstDay, @Param("lastDay") LocalDate lastDay,
			@Param("from") Instant from, @Param("zone") String zone);

	/**
	 * JPQL is enough here: a JOIN between two entities with no mapped relation ({@code ON} names the columns), and a
	 * constructor expression that builds the result records directly. {@link Limit} becomes SQL {@code LIMIT}.
	 */
	@Query("""
			SELECT new com.eduflow.enrollment.dashboard.DashboardRepository$LatestRow(
				e.id, e.courseId, e.studentId, s.fullName, s.email, e.status, e.reasonCode, e.createdAt)
			FROM Enrollment e LEFT JOIN StudentInfo s ON s.studentId = e.studentId
			ORDER BY e.createdAt DESC
			""")
	List<LatestRow> findLatest(Limit limit);

	interface EnrollmentCounts {

		long getTotal();

		long getConfirmed();

		long getCancelled();

		long getPending();
	}

	interface DailyCounts {

		LocalDate getDay();

		long getConfirmed();

		long getCancelled();

		long getPending();
	}

	/** {@code studentName} and {@code studentEmail} are null when the student is not copied yet. */
	record LatestRow(UUID id, UUID courseId, UUID studentId, String studentName, String studentEmail,
			EnrollmentStatus status, String reasonCode, Instant createdAt) {
	}
}
