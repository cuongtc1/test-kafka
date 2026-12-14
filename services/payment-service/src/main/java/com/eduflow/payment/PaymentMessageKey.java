package com.eduflow.payment;

import com.eduflow.common.message.MessageKey;

/** The message keys of payment-service. Their texts live in {@code messages.properties}. */
public enum PaymentMessageKey implements MessageKey {

	FAILURE_RATE_RANGE("event-monitor.validation.failureRateRange"),

	/** Reason codes of {@code PaymentFailed}: carried by the event, shown later by enrollment-service. */
	SAGA_CARD_EXPIRED("saga.error.cardExpired"),
	SAGA_INSUFFICIENT_FUNDS("saga.error.insufficientFunds"),
	SAGA_PAYMENT_DECLINED("saga.error.paymentDeclined");

	private final String code;

	PaymentMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}
}
