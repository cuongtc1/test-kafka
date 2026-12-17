package com.eduflow.notification.inbox;

import com.eduflow.notification.domain.NotificationType;
import java.time.Instant;
import java.util.UUID;

/**
 * One notification of SCR06, its texts rendered in the reader's locale.
 *
 * @param courseId the course it is about, for a link to its detail page; {@code null} for the welcome notification
 */
public record NotificationResponse(UUID id, NotificationType type, String title, String body, UUID courseId,
		boolean read, Instant createdAt) {
}
