package com.eduflow.enrollment.mine;

import com.eduflow.common.message.MessageResolver;
import com.eduflow.enrollment.EnrollmentMessageKey;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A student's own enrollments, newest first, with the cancellation reason as text. */
@Service
@Transactional(readOnly = true)
public class MyEnrollmentsService {

	private static final Logger log = LoggerFactory.getLogger(MyEnrollmentsService.class);

	private final EnrollmentRepository enrollments;
	private final MessageResolver messages;

	public MyEnrollmentsService(EnrollmentRepository enrollments, MessageResolver messages) {
		this.enrollments = enrollments;
		this.messages = messages;
	}

	/** All of them, or only those in one course when {@code courseId} is given (the course detail). */
	public List<MyEnrollmentResponse> list(UUID studentId, UUID courseId) {
		List<Enrollment> found = courseId == null ? enrollments.findByStudentIdOrderByCreatedAtDesc(studentId)
				: enrollments.findByStudentIdAndCourseIdOrderByCreatedAtDesc(studentId, courseId);
		return found.stream().map(this::toResponse).toList();
	}

	private MyEnrollmentResponse toResponse(Enrollment enrollment) {
		return new MyEnrollmentResponse(enrollment.getId(), enrollment.getCourseId(), enrollment.getStatus(),
				enrollment.getReasonCode(), reason(enrollment.getReasonCode()), enrollment.getCreatedAt(),
				enrollment.getUpdatedAt());
	}

	/** A code this service has no text for (a new reason added elsewhere) is shown as the code, and logged. */
	private String reason(String code) {
		if (code == null) {
			return null;
		}
		return EnrollmentMessageKey.byCode(code).map(messages::resolve).orElseGet(() -> {
			log.warn("No text for cancellation reason '{}'", code);
			return code;
		});
	}
}
