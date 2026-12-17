package com.eduflow.notification.directory;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.domain.CourseInfo;
import com.eduflow.notification.domain.CourseInfoRepository;
import com.eduflow.notification.domain.UserContact;
import com.eduflow.notification.domain.UserContactRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the local copies of users and courses ({@code user_contact}, {@code course_info}) in step with their owners'
 * events. Each event carries the full current state, so applying it is "insert or replace": the latest event wins.
 * The events of one user or course share a key, hence a partition, so they arrive in order.
 */
@Service
public class DirectoryService {

	/** The idempotency names of these steps in {@code processed_event}. */
	static final String CONTACT_CONSUMER = "notification-contact";
	static final String COURSE_CONSUMER = "notification-course";

	private static final Logger log = LoggerFactory.getLogger(DirectoryService.class);

	private final UserContactRepository contacts;
	private final CourseInfoRepository courses;
	private final ProcessedEventGuard guard;
	private final Clock clock;

	public DirectoryService(UserContactRepository contacts, CourseInfoRepository courses, ProcessedEventGuard guard,
			Clock clock) {
		this.contacts = contacts;
		this.courses = courses;
		this.guard = guard;
		this.clock = clock;
	}

	@Transactional
	public void saveContact(UUID eventId, UserRegistered user) {
		if (!guard.markProcessed(eventId, CONTACT_CONSUMER)) {
			return;
		}
		contacts.findById(user.userId()).ifPresentOrElse(
				contact -> contact.update(user.email(), user.fullName(), clock.instant()),
				() -> contacts.save(new UserContact(user.userId(), user.email(), user.fullName(), clock.instant())));
		log.info("Saved the contact of user {}", user.userId());
	}

	@Transactional
	public void saveCourse(UUID eventId, UUID courseId, String title) {
		if (!guard.markProcessed(eventId, COURSE_CONSUMER)) {
			return;
		}
		courses.findById(courseId).ifPresentOrElse(course -> course.update(title, clock.instant()),
				() -> courses.save(new CourseInfo(courseId, title, clock.instant())));
		log.info("Saved the title of course {}", courseId);
	}
}
