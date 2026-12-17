package com.eduflow.notification.inbox;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.domain.CourseInfoRepository;
import com.eduflow.notification.domain.Notification;
import com.eduflow.notification.domain.NotificationRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the in-app notifications (SCR06) from events. A step of its own, next to the emails: its own transaction and
 * idempotency name, so a failed email retried later does not add the notification twice, and the other way round.
 */
@Service
public class InboxService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "notification-inbox";

	private final NotificationRepository notifications;
	private final CourseInfoRepository courses;
	private final ProcessedEventGuard guard;
	private final Clock clock;

	public InboxService(NotificationRepository notifications, CourseInfoRepository courses, ProcessedEventGuard guard,
			Clock clock) {
		this.notifications = notifications;
		this.courses = courses;
		this.guard = guard;
		this.clock = clock;
	}

	@Transactional
	public void welcome(UUID eventId, UserRegistered user) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			notifications.save(Notification.welcome(user.userId(), user.fullName(), clock.instant()));
		}
	}

	/** @throws IllegalStateException when the course title is not copied yet: retried, then sent to the DLT */
	@Transactional
	public void enrollmentConfirmed(UUID eventId, EnrollmentConfirmed enrollment) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			notifications.save(Notification.enrollmentConfirmed(enrollment.studentId(), enrollment.courseId(),
					title(enrollment.courseId()), clock.instant()));
		}
	}

	/** @throws IllegalStateException when the course title is not copied yet: retried, then sent to the DLT */
	@Transactional
	public void enrollmentCancelled(UUID eventId, EnrollmentCancelled enrollment) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			notifications.save(Notification.enrollmentCancelled(enrollment.studentId(), enrollment.courseId(),
					title(enrollment.courseId()), enrollment.reasonCode(), clock.instant()));
		}
	}

	/** The title when it happened: a course renamed later keeps its old name in old notifications. */
	private String title(UUID courseId) {
		return courses.findById(courseId)
				.orElseThrow(() -> new IllegalStateException("No title for course " + courseId + " yet"))
				.getTitle();
	}
}
