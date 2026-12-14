package com.eduflow.payment.charge;

import com.eduflow.common.message.MessageKey;
import java.math.BigDecimal;
import java.util.UUID;

/** Where money is taken. EduFlow only has a simulation ({@link SimulatedPaymentGateway}). */
public interface PaymentGateway {

	/**
	 * Charges the student for one enrollment.
	 *
	 * @param enrollmentId
	 *            what a real gateway would get as idempotency key: charging the same enrollment twice (after a crash
	 *            and a redelivery) must not take the money twice
	 */
	Result charge(UUID enrollmentId, BigDecimal amount);

	/** Approved, or declined with a {@code saga.error.*} reason. */
	record Result(boolean approved, MessageKey declineReason) {

		public static Result approve() {
			return new Result(true, null);
		}

		public static Result decline(MessageKey reason) {
			return new Result(false, reason);
		}
	}
}
