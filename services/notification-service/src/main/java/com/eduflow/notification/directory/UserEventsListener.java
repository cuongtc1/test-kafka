package com.eduflow.notification.directory;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.UserRegistered;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumes {@code eduflow.user.events} in the {@code notification-service} group to keep contact details. */
@Component
public class UserEventsListener {

	private final DirectoryService directory;

	public UserEventsListener(DirectoryService directory) {
		this.directory = directory;
	}

	@KafkaListener(topics = EventTopics.USER_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof UserRegistered user) {
			directory.saveContact(event.eventId(), user);
		}
	}
}
