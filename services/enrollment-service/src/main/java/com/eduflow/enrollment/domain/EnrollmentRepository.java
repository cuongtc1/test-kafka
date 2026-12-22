package com.eduflow.enrollment.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID>, JpaSpecificationExecutor<Enrollment> {

	/**
	 * One enrollment, its row locked until the transaction ends ({@code SELECT ... FOR UPDATE}). Every change of status
	 * starts here: an admin may cancel at the very moment the saga confirms. The second one waits for the first, then
	 * reads the status it left. A pessimistic lock rather than the {@code @Version} of a course: the loser must not run
	 * again, it must decide on the new status, and two writers on one enrollment are rare and short.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Enrollment> findForUpdateById(UUID id);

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

	/**
	 * A student's enrollments with their timelines, newest first: served by the index {@code ix_enrollment_student}.
	 * The entity graph avoids the N+1 problem: without it, reading {@code getEvents()} of each enrollment would send
	 * one more SELECT per enrollment, every second while a page polls.
	 */
	@EntityGraph(attributePaths = "events")
	List<Enrollment> findWithEventsByStudentIdOrderByCreatedAtDesc(UUID studentId);

	/** A student's enrollments in one course, newest first (a cancelled one may be followed by a new request). */
	@EntityGraph(attributePaths = "events")
	List<Enrollment> findWithEventsByStudentIdAndCourseIdOrderByCreatedAtDesc(UUID studentId, UUID courseId);
}
