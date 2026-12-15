package com.eduflow.enrollment.outcome;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The last step of the enrollment saga: the enrollment becomes CONFIRMED or CANCELLED, and the outcome is published
 * for notification-service (phase 6).
 *
 * <p>
 * Each method is one transaction: the {@code processed_event} mark, the new status and the event in the outbox are
 * saved together, or not at all.
 */
@Service
public class EnrollmentOutcomeService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "enrollment-outcome";

	private static final Logger log = LoggerFactory.getLogger(EnrollmentOutcomeService.class);

	private final EnrollmentRepository enrollments;
	private final ProcessedEventGuard guard;
	private final OutboxWriter outbox;

	public EnrollmentOutcomeService(EnrollmentRepository enrollments, ProcessedEventGuard guard, OutboxWriter outbox) {
		this.enrollments = enrollments;
		this.guard = guard;
		this.outbox = outbox;
	}

	/**
	 * @throws IllegalStateException
	 *             when the enrollment is unknown or no longer pending: nothing is saved, the record ends up in the DLT
	 */
	@Transactional
	public void confirm(UUID eventId, UUID enrollmentId) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping event {}: already processed", eventId);
			return;
		}
		Enrollment enrollment = find(enrollmentId);
		// No save(): the entity is managed, Hibernate writes the new status at commit (dirty checking)
		enrollment.confirm();
		outbox.add(new EnrollmentConfirmed(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId()));
		log.info("Confirmed enrollment {}", enrollmentId);
	}

	/**
	 * @throws IllegalStateException
	 *             when the enrollment is unknown or no longer pending: nothing is saved, the record ends up in the DLT
	 */
	@Transactional
	public void cancel(UUID eventId, UUID enrollmentId, String reasonCode) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping event {}: already processed", eventId);
			return;
		}
		Enrollment enrollment = find(enrollmentId);
		enrollment.cancel(reasonCode);
		outbox.add(new EnrollmentCancelled(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId(),
				reasonCode));
		log.info("Cancelled enrollment {}: {}", enrollmentId, reasonCode);
	}

	private Enrollment find(UUID enrollmentId) {
		return enrollments.findById(enrollmentId)
				.orElseThrow(() -> new IllegalStateException("Unknown enrollment " + enrollmentId));
	}
}
