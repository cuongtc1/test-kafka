package com.eduflow.enrollment.mine;

import com.eduflow.enrollment.ReasonTexts;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A student's own enrollments, newest first, with the cancellation reason as text. */
@Service
@Transactional(readOnly = true)
public class MyEnrollmentsService {

	private final EnrollmentRepository enrollments;
	private final ReasonTexts reasons;

	public MyEnrollmentsService(EnrollmentRepository enrollments, ReasonTexts reasons) {
		this.enrollments = enrollments;
		this.reasons = reasons;
	}

	/** All of them, or only those in one course when {@code courseId} is given (the course detail). */
	public List<MyEnrollmentResponse> list(UUID studentId, UUID courseId) {
		List<Enrollment> found = courseId == null ? enrollments.findByStudentIdOrderByCreatedAtDesc(studentId)
				: enrollments.findByStudentIdAndCourseIdOrderByCreatedAtDesc(studentId, courseId);
		return found.stream().map(this::toResponse).toList();
	}

	private MyEnrollmentResponse toResponse(Enrollment enrollment) {
		return new MyEnrollmentResponse(enrollment.getId(), enrollment.getCourseId(), enrollment.getStatus(),
				enrollment.getReasonCode(), reasons.of(enrollment.getReasonCode()), enrollment.getCreatedAt(),
				enrollment.getUpdatedAt());
	}
}
