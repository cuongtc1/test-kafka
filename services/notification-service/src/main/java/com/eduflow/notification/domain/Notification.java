package com.eduflow.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

/** One in-app notification of a user (SCR06). Unread until {@link #markRead} is called. */
@Entity
@Table(name = "notification")
public class Notification {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 40, updatable = false)
	private NotificationType type;

	/**
	 * A JSON array in a JSONB column: Hibernate turns the list into JSON and back ({@link SqlTypes#JSON}), no
	 * converter or extra table needed.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, updatable = false)
	private List<String> args;

	@Column(name = "course_id", updatable = false)
	private UUID courseId;

	@Column(name = "reason_code", length = 100, updatable = false)
	private String reasonCode;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "read_at")
	private Instant readAt;

	/** For Hibernate only. */
	protected Notification() {
	}

	private Notification(UUID userId, NotificationType type, List<String> args, UUID courseId, String reasonCode,
			Instant at) {
		this.userId = userId;
		this.type = type;
		this.args = List.copyOf(args);
		this.courseId = courseId;
		this.reasonCode = reasonCode;
		this.createdAt = at;
	}

	public static Notification welcome(UUID userId, String fullName, Instant at) {
		return new Notification(userId, NotificationType.WELCOME, List.of(fullName), null, null, at);
	}

	public static Notification enrollmentConfirmed(UUID userId, UUID courseId, String courseTitle, Instant at) {
		return new Notification(userId, NotificationType.ENROLLMENT_CONFIRMED, List.of(courseTitle), courseId, null,
				at);
	}

	public static Notification enrollmentCancelled(UUID userId, UUID courseId, String courseTitle, String reasonCode,
			Instant at) {
		return new Notification(userId, NotificationType.ENROLLMENT_CANCELLED, List.of(courseTitle), courseId,
				reasonCode, at);
	}

	/** Reading it again keeps the first time. */
	public void markRead(Instant at) {
		if (readAt == null) {
			readAt = at;
		}
	}

	public boolean isRead() {
		return readAt != null;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public NotificationType getType() {
		return type;
	}

	public List<String> getArgs() {
		return args;
	}

	public UUID getCourseId() {
		return courseId;
	}

	public String getReasonCode() {
		return reasonCode;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getReadAt() {
		return readAt;
	}
}
