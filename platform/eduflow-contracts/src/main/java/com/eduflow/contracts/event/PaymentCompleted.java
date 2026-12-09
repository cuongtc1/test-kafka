package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.math.BigDecimal;
import java.util.UUID;

/** Saga step 3 (success): the simulated payment went through. enrollment-service confirms the enrollment. */
public record PaymentCompleted(UUID enrollmentId, UUID paymentId, BigDecimal amount) implements EventPayload {

	public PaymentCompleted {
		requireNonNull(enrollmentId, "enrollmentId");
		requireNonNull(paymentId, "paymentId");
		requireNonNull(amount, "amount");
	}

	@Override
	public String key() {
		return enrollmentId.toString();
	}
}
