package com.eduflow.notification.directory;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.email.AccountMailService;
import com.eduflow.notification.inbox.InboxService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.user.events} in the {@code notification-service} group: keeps the contact details, then
 * welcomes the new student in the app and by email.
 *
 * <p>
 * Three steps, each with its own transaction and its own idempotency name: a retry after a failed email finds the
 * contact already saved (skipped) and only sends the email again.
 */
@Component
public class UserEventsListener {

	private final DirectoryService directory;
	private final InboxService inbox;
	private final AccountMailService accountMails;

	public UserEventsListener(DirectoryService directory, InboxService inbox, AccountMailService accountMails) {
		this.directory = directory;
		this.inbox = inbox;
		this.accountMails = accountMails;
	}

	@KafkaListener(topics = EventTopics.USER_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof UserRegistered user) {
			directory.saveContact(event.eventId(), user);
			inbox.welcome(event.eventId(), user);
			accountMails.welcome(event.eventId(), user);
		}
	}
}
