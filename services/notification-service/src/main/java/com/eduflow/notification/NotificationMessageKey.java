package com.eduflow.notification;

import com.eduflow.common.message.MessageKey;
import java.util.Arrays;
import java.util.Optional;

/** The message keys of notification-service. Their texts live in {@code messages.properties}. */
public enum NotificationMessageKey implements MessageKey {

	// SCR06: titles and bodies of the in-app notifications ({@code NotificationType}), and the inbox actions.
	NOTIFICATIONS_WELCOME_BODY("notifications.info.welcomeBody"),
	NOTIFICATIONS_WELCOME_TITLE("notifications.info.welcomeTitle"),
	NOTIFICATIONS_ALL_READ("notifications.success.allRead"),
	NOTIFICATIONS_ENROLLMENT_CONFIRMED_BODY("notifications.success.enrollmentConfirmedBody"),
	NOTIFICATIONS_ENROLLMENT_CONFIRMED_TITLE("notifications.success.enrollmentConfirmedTitle"),
	NOTIFICATIONS_ENROLLMENT_CANCELLED_BODY("notifications.warning.enrollmentCancelledBody"),
	NOTIFICATIONS_ENROLLMENT_CANCELLED_TITLE("notifications.warning.enrollmentCancelledTitle"),

	// SCR10: the Dead Letter Topic browser.
	EVENT_MONITOR_ALREADY_REPLAYED("event-monitor.error.alreadyReplayed"),
	EVENT_MONITOR_DEAD_LETTER_NOT_FOUND("event-monitor.error.deadLetterNotFound"),
	EVENT_MONITOR_REPLAYED("event-monitor.success.replayed"),

	// Cancellation reasons. Other services decide them and put only the key in their events; the cancellation email
	// and notification quote their text.
	SAGA_CANCELLED_BY_ADMIN("saga.error.cancelledByAdmin"),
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
