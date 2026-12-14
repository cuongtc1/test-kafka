package com.eduflow.payment.charge;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.PaymentCompleted;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.payment.domain.Payment;
import com.eduflow.payment.domain.PaymentRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the gateway's answer and tells the saga: the {@code processed_event} mark, the payment row and the
 * {@code PaymentCompleted} / {@code PaymentFailed} event in the outbox are saved in one transaction.
 */
@Service
public class PaymentService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "payment-charge";

	private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

	private final PaymentRepository payments;
	private final ProcessedEventGuard guard;
	private final OutboxWriter outbox;
	private final Clock clock;

	public PaymentService(PaymentRepository payments, ProcessedEventGuard guard, OutboxWriter outbox, Clock clock) {
		this.payments = payments;
		this.guard = guard;
		this.outbox = outbox;
		this.clock = clock;
	}

	/** Whether this enrollment was already charged: lets the listener skip the slow gateway call for a duplicate. */
	@Transactional(readOnly = true)
	public boolean alreadyCharged(UUID enrollmentId) {
		return payments.existsByEnrollmentId(enrollmentId);
	}

	@Transactional
	public void record(UUID eventId, SeatReserved seat, PaymentGateway.Result result) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			log.info("Skipping SeatReserved {}: already processed", eventId);
			return;
		}
		if (result.approved()) {
			Payment payment = payments.save(Payment.completed(seat.enrollmentId(), seat.courseId(), seat.studentId(),
					seat.price(), clock.instant()));
			outbox.add(new PaymentCompleted(seat.enrollmentId(), payment.getId(), seat.price()));
			log.info("Payment {} completed for enrollment {}: {} VND", payment.getId(), seat.enrollmentId(),
					seat.price());
		}
		else {
			String reason = result.declineReason().code();
			payments.save(Payment.failed(seat.enrollmentId(), seat.courseId(), seat.studentId(), seat.price(), reason,
					clock.instant()));
			outbox.add(new PaymentFailed(seat.enrollmentId(), seat.courseId(), reason));
			log.info("Payment failed for enrollment {}: {}", seat.enrollmentId(), reason);
		}
	}
}
