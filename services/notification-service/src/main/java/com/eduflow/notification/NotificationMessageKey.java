package com.eduflow.notification;

import com.eduflow.common.message.MessageKey;
import java.util.Arrays;
import java.util.Optional;

/** The message keys of notification-service. Their texts live in {@code messages.properties}. */
public enum NotificationMessageKey implements MessageKey {

	// Cancellation reasons. Other services decide them and put only the key in their events; the cancellation email
	// quotes their text.
	SAGA_CARD_EXPIRED("saga.error.cardExpired"),
	SAGA_COURSE_UNAVAILABLE("saga.error.courseUnavailable"),
	SAGA_INSUFFICIENT_FUNDS("saga.error.insufficientFunds"),
	SAGA_PAYMENT_DECLINED("saga.error.paymentDeclined"),
	SAGA_SEAT_UNAVAILABLE("saga.error.seatUnavailable");

	private final String code;

	NotificationMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}

	/** The key with this code, e.g. the {@code reasonCode} of an EnrollmentCancelled. */
	public static Optional<NotificationMessageKey> byCode(String code) {
		return Arrays.stream(values()).filter(key -> key.code.equals(code)).findFirst();
	}
}
