package com.eduflow.notification.email;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.common.message.MessageResolver;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.notification.NotificationMessageKey;
import com.eduflow.notification.domain.CourseInfoRepository;
import com.eduflow.notification.domain.UserContact;
import com.eduflow.notification.domain.UserContactRepository;
import com.eduflow.notification.mail.MailTemplate;
import com.eduflow.notification.mail.Mailer;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tells the student how the enrollment saga ended. The events only carry ids: the address, the name and the course
 * title come from the local copies ({@code user_contact}, {@code course_info}).
 *
 * <p>
 * Those copies are filled from other topics, read by other threads: in rare cases the enrollment event is read first
 * (a brand-new student or course). Then this throws, the Kafka error handler retries a moment later, when the copy is
 * usually there, and after the last attempt the record goes to the DLT, where it can be replayed.
 */
@Service
public class EnrollmentMailService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "notification-enrollment-mail";

	private static final Logger log = LoggerFactory.getLogger(EnrollmentMailService.class);

	private final UserContactRepository contacts;
	private final CourseInfoRepository courses;
	private final ProcessedEventGuard guard;
	private final Mailer mailer;
	private final MessageResolver messages;

	public EnrollmentMailService(UserContactRepository contacts, CourseInfoRepository courses,
			ProcessedEventGuard guard, Mailer mailer, MessageResolver messages) {
		this.contacts = contacts;
		this.courses = courses;
		this.guard = guard;
		this.mailer = mailer;
		this.messages = messages;
	}

	@Transactional
	public void confirmed(UUID eventId, EnrollmentConfirmed enrollment) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			UserContact student = contact(enrollment.studentId());
			mailer.send(student.getEmail(), MailTemplate.ENROLLMENT_CONFIRMED, student.getFullName(),
					title(enrollment.courseId()));
		}
	}

	@Transactional
	public void cancelled(UUID eventId, EnrollmentCancelled enrollment) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			UserContact student = contact(enrollment.studentId());
			mailer.send(student.getEmail(), MailTemplate.ENROLLMENT_CANCELLED, student.getFullName(),
					title(enrollment.courseId()), reason(enrollment.reasonCode()));
		}
	}

	private UserContact contact(UUID userId) {
		return contacts.findById(userId)
				.orElseThrow(() -> new IllegalStateException("No contact for user " + userId + " yet"));
	}

	private String title(UUID courseId) {
		return courses.findById(courseId)
				.orElseThrow(() -> new IllegalStateException("No title for course " + courseId + " yet"))
				.getTitle();
	}

	/** A reason this service has no text for (added elsewhere later) is quoted as its code, and logged. */
	private String reason(String code) {
		return NotificationMessageKey.byCode(code).map(messages::resolve).orElseGet(() -> {
			log.warn("No text for cancellation reason '{}'", code);
			return code;
		});
	}
}
