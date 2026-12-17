package com.eduflow.notification.inbox;

import com.eduflow.common.message.MessageResolver;
import com.eduflow.notification.NotificationMessageKey;
import com.eduflow.notification.domain.Notification;
import org.springframework.stereotype.Component;

/**
 * Turns a stored notification (type + arguments) into its title and body. Rendering on read, not on write, means a
 * reworded text or another locale applies to old notifications too.
 */
@Component
class NotificationTexts {

	private final MessageResolver messages;

	NotificationTexts(MessageResolver messages) {
		this.messages = messages;
	}

	NotificationResponse render(Notification notification) {
		Object[] args = notification.getArgs().toArray();
		String title;
		String body;
		switch (notification.getType()) {
			case WELCOME -> {
				title = messages.resolve(NotificationMessageKey.NOTIFICATIONS_WELCOME_TITLE);
				body = messages.resolve(NotificationMessageKey.NOTIFICATIONS_WELCOME_BODY, args);
			}
			case ENROLLMENT_CONFIRMED -> {
				title = messages.resolve(NotificationMessageKey.NOTIFICATIONS_ENROLLMENT_CONFIRMED_TITLE);
				body = messages.resolve(NotificationMessageKey.NOTIFICATIONS_ENROLLMENT_CONFIRMED_BODY, args);
			}
			case ENROLLMENT_CANCELLED -> {
				title = messages.resolve(NotificationMessageKey.NOTIFICATIONS_ENROLLMENT_CANCELLED_TITLE);
				body = messages.resolve(NotificationMessageKey.NOTIFICATIONS_ENROLLMENT_CANCELLED_BODY, args[0],
						reason(notification.getReasonCode()));
			}
			default -> throw new IllegalStateException("No texts for " + notification.getType());
		}
		return new NotificationResponse(notification.getId(), notification.getType(), title, body,
				notification.getCourseId(), notification.isRead(), notification.getCreatedAt());
	}

	/** An unknown code shows as-is, like a missing message: visible, but the list still loads. */
	private String reason(String code) {
		return NotificationMessageKey.byCode(code).map(messages::resolve).orElse(code);
	}
}
