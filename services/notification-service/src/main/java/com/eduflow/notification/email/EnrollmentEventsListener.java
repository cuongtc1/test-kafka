package com.eduflow.notification.email;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumes {@code eduflow.enrollment.events} in the {@code notification-service} group: the end of each saga. */
@Component
public class EnrollmentEventsListener {

	private final EnrollmentMailService mails;

	public EnrollmentEventsListener(EnrollmentMailService mails) {
		this.mails = mails;
	}

	/** The topic also carries EnrollmentRequested: no email while the saga runs. */
	@KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
	public void on(EventEnvelope<?> event) {
		switch (event.payload()) {
			case EnrollmentConfirmed confirmed -> mails.confirmed(event.eventId(), confirmed);
			case EnrollmentCancelled cancelled -> mails.cancelled(event.eventId(), cancelled);
			default -> {
				// the saga is still running
			}
		}
	}
}
