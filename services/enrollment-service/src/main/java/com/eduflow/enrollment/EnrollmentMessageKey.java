package com.eduflow.enrollment;

import com.eduflow.common.message.MessageKey;
import java.util.Arrays;
import java.util.Optional;

/** The message keys of enrollment-service. Their texts live in {@code messages.properties}. */
public enum EnrollmentMessageKey implements MessageKey {

	ALREADY_ENROLLED("course-detail.error.alreadyEnrolled"),

	DASHBOARD_UNKNOWN_TIME_ZONE("dashboard.error.unknownTimeZone"),

	ENROLLMENT_NOT_FOUND("enrollment-admin.error.notFound"),
	ENROLLMENT_NOT_PENDING("enrollment-admin.error.notPending"),

	// Cancellation reasons. Other services decide them and put only the key in their events (course-service:
	// SeatRejected, payment-service: PaymentFailed); this service turns the stored key into text for the student.
	SAGA_CANCELLED_BY_ADMIN("saga.error.cancelledByAdmin"), // the only one decided here (SCR09)
	SAGA_CARD_EXPIRED("saga.error.cardExpired"),
	SAGA_COURSE_UNAVAILABLE("saga.error.courseUnavailable"),
	SAGA_INSUFFICIENT_FUNDS("saga.error.insufficientFunds"),
	SAGA_PAYMENT_DECLINED("saga.error.paymentDeclined"),
	SAGA_SEAT_UNAVAILABLE("saga.error.seatUnavailable");

	private final String code;

	EnrollmentMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}

	/** The key with this code, e.g. the {@code reason_code} of a cancelled enrollment. */
	public static Optional<EnrollmentMessageKey> byCode(String code) {
		return Arrays.stream(values()).filter(key -> key.code.equals(code)).findFirst();
	}
}
