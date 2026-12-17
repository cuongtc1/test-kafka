package com.eduflow.notification.directory;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.email.AccountMailService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.user.events} in the {@code notification-service} group: keeps the contact details, then
 * welcomes the new student.
 *
 * <p>
 * Two steps, each with its own transaction and its own idempotency name: a retry after a failed email finds the
 * contact already saved (skipped) and only sends the email again.
 */
@Component
public class UserEventsListener {

	private final DirectoryService directory;
	private final AccountMailService accountMails;

	public UserEventsListener(DirectoryService directory, AccountMailService accountMails) {
		this.directory = directory;
		this.accountMails = accountMails;
	}

	@KafkaListener(topics = EventTopics.USER_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof UserRegistered user) {
			directory.saveContact(event.eventId(), user);
			accountMails.welcome(event.eventId(), user);
		}
	}
}
