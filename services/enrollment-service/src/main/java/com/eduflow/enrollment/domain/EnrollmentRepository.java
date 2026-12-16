package com.eduflow.enrollment.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

	/** Derived query: {@code SELECT ... WHERE student_id = ? AND course_id = ? AND status IN (...)}, as an exists. */
	boolean existsByStudentIdAndCourseIdAndStatusIn(UUID studentId, UUID courseId,
			Collection<EnrollmentStatus> statuses);

	/** A student's enrollments, newest first: served by the index {@code ix_enrollment_student}. */
	List<Enrollment> findByStudentIdOrderByCreatedAtDesc(UUID studentId);

	/** A student's enrollments in one course, newest first (a cancelled one may be followed by a new request). */
	List<Enrollment> findByStudentIdAndCourseIdOrderByCreatedAtDesc(UUID studentId, UUID courseId);
}
