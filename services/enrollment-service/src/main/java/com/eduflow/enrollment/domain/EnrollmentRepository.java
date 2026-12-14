package com.eduflow.enrollment.domain;

import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

	/** Derived query: {@code SELECT ... WHERE student_id = ? AND course_id = ? AND status IN (...)}, as an exists. */
	boolean existsByStudentIdAndCourseIdAndStatusIn(UUID studentId, UUID courseId,
			Collection<EnrollmentStatus> statuses);
}
