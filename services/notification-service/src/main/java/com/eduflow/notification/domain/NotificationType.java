package com.eduflow.notification.domain;

/** What a notification is about. Each type has a title and a body message (NotificationMessageKey). */
public enum NotificationType {

	/** args: full name. */
	WELCOME,

	/** args: course title. */
	ENROLLMENT_CONFIRMED,

	/** args: course title; the reason comes from {@code reason_code}. */
	ENROLLMENT_CANCELLED
}
