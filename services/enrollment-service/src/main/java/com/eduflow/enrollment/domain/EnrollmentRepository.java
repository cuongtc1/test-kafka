package com.eduflow.enrollment.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID>, JpaSpecificationExecutor<Enrollment> {

	/**
	 * One enrollment with its timeline, in a single SELECT ({@code LEFT JOIN enrollment_event}): {@code events} is
	 * LAZY in the mapping, the entity graph makes it EAGER for this query only. The JPQL equivalent is
	 * {@code SELECT e FROM Enrollment e LEFT JOIN FETCH e.events WHERE e.id = :id}. "WithEvents" is only a name: Spring
	 * Data ignores the words between {@code find} and {@code By}.
	 */
	@EntityGraph(attributePaths = "events")
	Optional<Enrollment> findWithEventsById(UUID id);

	/** Derived query: {@code SELECT ... WHERE student_id = ? AND course_id = ? AND status IN (...)}, as an exists. */
	boolean existsByStudentIdAndCourseIdAndStatusIn(UUID studentId, UUID courseId,
			Collection<EnrollmentStatus> statuses);

	/** A student's enrollments, newest first: served by the index {@code ix_enrollment_student}. */
	List<Enrollment> findByStudentIdOrderByCreatedAtDesc(UUID studentId);

	/** A student's enrollments in one course, newest first (a cancelled one may be followed by a new request). */
	List<Enrollment> findByStudentIdAndCourseIdOrderByCreatedAtDesc(UUID studentId, UUID courseId);
}
