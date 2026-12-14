package com.eduflow.payment;

/**
 * Bean Validation message templates for the {@code *.validation.*} keys of {@link PaymentMessageKey}. Annotation
 * attributes need compile-time constants, so the enum cannot be used there directly.
 */
public final class PaymentValidation {

	public static final String FAILURE_RATE_RANGE = "{event-monitor.validation.failureRateRange}";

	private PaymentValidation() {
	}
}
