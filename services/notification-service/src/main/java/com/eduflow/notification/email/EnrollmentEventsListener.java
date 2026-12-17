package com.eduflow.notification.email;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.notification.inbox.InboxService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.enrollment.events} in the {@code notification-service} group: at the end of each saga, an
 * in-app notification, then an email. Each step has its own transaction and idempotency name; a retry redoes only the
 * step that failed.
 */
@Component
public class EnrollmentEventsListener {

	private final InboxService inbox;
	private final EnrollmentMailService mails;

	public EnrollmentEventsListener(InboxService inbox, EnrollmentMailService mails) {
		this.inbox = inbox;
		this.mails = mails;
	}

	/** The topic also carries EnrollmentRequested: no email while the saga runs. */
	@KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
	public void on(EventEnvelope<?> event) {
		switch (event.payload()) {
			case EnrollmentConfirmed confirmed -> {
				inbox.enrollmentConfirmed(event.eventId(), confirmed);
				mails.confirmed(event.eventId(), confirmed);
			}
			case EnrollmentCancelled cancelled -> {
				inbox.enrollmentCancelled(event.eventId(), cancelled);
				mails.cancelled(event.eventId(), cancelled);
			}
			default -> {
				// the saga is still running
			}
		}
	}
}
