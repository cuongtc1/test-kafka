package com.eduflow.enrollment.enroll;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.enrollment.EnrollmentMessageKey;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Starts the enrollment saga: saves a {@code PENDING} enrollment and, in the same transaction, the
 * {@code EnrollmentRequested} event in the outbox. The outbox relay publishes it; course-service answers with
 * {@code SeatReserved} or {@code SeatRejected} (step 5.2).
 *
 * <p>
 * The course is not checked here: enrollment-service owns no course data and does not call course-service. An unknown
 * or unpublished course is rejected by the saga, like a full one.
 */
@Service
public class EnrollService {

	/** The statuses that block a new request for the same course. */
	static final Set<EnrollmentStatus> ACTIVE = EnumSet.of(EnrollmentStatus.PENDING, EnrollmentStatus.CONFIRMED);

	private static final String ACTIVE_INDEX = "uq_enrollment_active";

	private final EnrollmentRepository enrollments;
	private final OutboxWriter outbox;

	public EnrollService(EnrollmentRepository enrollments, OutboxWriter outbox) {
		this.enrollments = enrollments;
		this.outbox = outbox;
	}

	@Transactional
	public EnrollmentResponse enroll(UUID courseId, UUID studentId) {
		// The common case gets a clear answer without touching the index
		if (enrollments.existsByStudentIdAndCourseIdAndStatusIn(studentId, courseId, ACTIVE)) {
			throw alreadyEnrolled();
		}
		Enrollment enrollment;
		try {
			// Flush now, not at commit: a racing duplicate then fails here, where it can become a 409
			enrollment = enrollments.saveAndFlush(Enrollment.request(courseId, studentId));
		}
		catch (DataIntegrityViolationException e) {
			if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(ACTIVE_INDEX)) {
				throw alreadyEnrolled(); // two clicks raced past the check above: the index stopped the second one
			}
			throw e;
		}
		// First line of the timeline: inserted at commit through the cascade, with the outbox row
		enrollment.record(outbox.add(new EnrollmentRequested(enrollment.getId(), courseId, studentId)));
		return EnrollmentResponse.of(enrollment);
	}

	private static BusinessException alreadyEnrolled() {
		return BusinessException.conflict(EnrollmentMessageKey.ALREADY_ENROLLED);
	}
}
