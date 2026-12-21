package com.eduflow.enrollment.admin;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.enrollment.EnrollmentMessageKey;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * An admin cancels an enrollment whose saga is stuck, e.g. because an answer sits in a Dead Letter Topic (SCR09).
 *
 * <p>
 * Nobody can stop the other services: they may be reserving the seat or charging at this moment. So this only ends the
 * enrollment here and tells everyone with {@code EnrollmentCancelled}; course-service gives the seat back when it
 * reads it, and answers that arrive later are recorded and ignored by {@code EnrollmentOutcomeService}.
 */
@Service
public class AdminCancelService {

	private static final Logger log = LoggerFactory.getLogger(AdminCancelService.class);

	private final EnrollmentRepository enrollments;
	private final OutboxWriter outbox;

	public AdminCancelService(EnrollmentRepository enrollments, OutboxWriter outbox) {
		this.enrollments = enrollments;
		this.outbox = outbox;
	}

	@Transactional
	public void cancel(UUID enrollmentId) {
		Enrollment enrollment = enrollments.findForUpdateById(enrollmentId)
				.orElseThrow(() -> BusinessException.notFound(EnrollmentMessageKey.ENROLLMENT_NOT_FOUND));
		if (enrollment.getStatus() != EnrollmentStatus.PENDING) {
			throw BusinessException.conflict(EnrollmentMessageKey.ENROLLMENT_NOT_PENDING);
		}
		enrollment.cancelByAdmin();
		enrollment.record(outbox.add(new EnrollmentCancelled(enrollment.getId(), enrollment.getCourseId(),
				enrollment.getStudentId(), enrollment.getReasonCode())));
		log.info("An admin cancelled enrollment {}", enrollmentId);
	}
}
