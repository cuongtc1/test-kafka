package com.eduflow.notification.inbox;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.common.message.MessageResolver;
import com.eduflow.notification.NotificationMessageKey;
import com.eduflow.notification.domain.Notification;
import com.eduflow.notification.domain.NotificationRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What a user does with their own notifications (SCR06 and the bell). */
@Service
public class MyNotificationsService {

	private final NotificationRepository notifications;
	private final NotificationTexts texts;
	private final MessageResolver messages;
	private final Clock clock;

	public MyNotificationsService(NotificationRepository notifications, NotificationTexts texts,
			MessageResolver messages, Clock clock) {
		this.notifications = notifications;
		this.texts = texts;
		this.messages = messages;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Page<NotificationResponse> list(UUID userId, Pageable pageable) {
		return notifications.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(texts::render);
	}

	@Transactional(readOnly = true)
	public long unreadCount(UUID userId) {
		return notifications.countByUserIdAndReadAtIsNull(userId);
	}

	/**
	 * One notification: load it, change the entity, and let Hibernate's dirty checking write the UPDATE at commit. No
	 * {@code save} call is needed for an entity the persistence context already manages.
	 */
	@Transactional
	public void markRead(UUID userId, UUID id) {
		Notification notification = notifications.findByIdAndUserId(id, userId)
				.orElseThrow(() -> BusinessException.notFound(CommonMessageKey.NOT_FOUND));
		notification.markRead(clock.instant());
	}

	/** All of them: one bulk UPDATE, see {@link NotificationRepository#markAllRead}. */
	@Transactional
	public ReadAllResponse markAllRead(UUID userId) {
		int count = notifications.markAllRead(userId, clock.instant());
		NotificationMessageKey key = NotificationMessageKey.NOTIFICATIONS_ALL_READ;
		return new ReadAllResponse(count, key.code(), messages.resolve(key, count));
	}

	/**
	 * @param count how many were unread
	 * @param messageKey for programs
	 * @param message for people: already translated, shown as-is
	 */
	public record ReadAllResponse(int count, String messageKey, String message) {
	}
}
