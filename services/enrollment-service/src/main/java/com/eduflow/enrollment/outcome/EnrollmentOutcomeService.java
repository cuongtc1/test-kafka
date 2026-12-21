package com.eduflow.enrollment.outcome;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.EventEnvelope;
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
 * for notification-service (phase 6). Every answer, and the outcome itself, is added to the enrollment's timeline.
 *
 * <p>
 * Each method is one transaction: the {@code processed_event} mark, the new status, the timeline rows and the event in
 * the outbox are saved together, or not at all.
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
	 *             when the enrollment is unknown or already ended by the saga: nothing is saved, the record ends up in
	 *             the DLT. After a cancellation by an admin the answer is only added to the timeline.
	 */
	@Transactional
	public void confirm(EventEnvelope<?> answer, UUID enrollmentId) {
		if (!guard.markProcessed(answer.eventId(), CONSUMER)) {
			log.info("Skipping event {}: already processed", answer.eventId());
			return;
		}
		Enrollment enrollment = findForUpdate(enrollmentId);
		enrollment.record(answer);
		if (isTooLate(enrollment, answer)) {
			return;
		}
		// No save(): the entity is managed, Hibernate writes the new status at commit (dirty checking) and inserts the
		// new timeline rows (cascade)
		enrollment.confirm();
		enrollment.record(outbox.add(
				new EnrollmentConfirmed(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId())));
		log.info("Confirmed enrollment {}", enrollmentId);
	}

	/**
	 * @throws IllegalStateException
	 *             when the enrollment is unknown or already ended by the saga: nothing is saved, the record ends up in
	 *             the DLT. After a cancellation by an admin the answer is only added to the timeline.
	 */
	@Transactional
	public void cancel(EventEnvelope<?> answer, UUID enrollmentId, String reasonCode) {
		if (!guard.markProcessed(answer.eventId(), CONSUMER)) {
			log.info("Skipping event {}: already processed", answer.eventId());
			return;
		}
		Enrollment enrollment = findForUpdate(enrollmentId);
		enrollment.record(answer);
		if (isTooLate(enrollment, answer)) {
			return;
		}
		enrollment.cancel(reasonCode);
		enrollment.record(outbox.add(new EnrollmentCancelled(enrollment.getId(), enrollment.getCourseId(),
				enrollment.getStudentId(), reasonCode)));
		log.info("Cancelled enrollment {}: {}", enrollmentId, reasonCode);
	}

	/**
	 * An answer that does not change the status (SeatReserved: the payment decides): only added to the timeline.
	 *
	 * @throws IllegalStateException
	 *             when the enrollment is unknown: nothing is saved, the record ends up in the DLT
	 */
	@Transactional
	public void record(EventEnvelope<?> answer, UUID enrollmentId) {
		if (!guard.markProcessed(answer.eventId(), CONSUMER)) {
			log.info("Skipping event {}: already processed", answer.eventId());
			return;
		}
		find(enrollmentId).record(answer);
	}

	/**
	 * An admin cancelled while this answer was on its way: expected, not a bug, so no DLT. The seat is given back by
	 * course-service, which reads EnrollmentCancelled. A completed payment is not refunded (not modelled).
	 */
	private static boolean isTooLate(Enrollment enrollment, EventEnvelope<?> answer) {
		if (!enrollment.isCancelledByAdmin()) {
			return false;
		}
		log.warn("{} arrived after an admin cancelled enrollment {}: only recorded in its timeline", answer.type(),
				enrollment.getId());
		return true;
	}

	private Enrollment findForUpdate(UUID enrollmentId) {
		return enrollments.findForUpdateById(enrollmentId)
				.orElseThrow(() -> new IllegalStateException("Unknown enrollment " + enrollmentId));
	}

	private Enrollment find(UUID enrollmentId) {
		return enrollments.findById(enrollmentId)
				.orElseThrow(() -> new IllegalStateException("Unknown enrollment " + enrollmentId));
	}
}
