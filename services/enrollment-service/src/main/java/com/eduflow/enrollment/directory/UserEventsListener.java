package com.eduflow.enrollment.directory;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.UserRegistered;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.user.events} in the {@code enrollment-service} group. The group already had committed offsets
 * on its other topics, but none on this one: {@code auto-offset-reset: earliest} applies, so the first start reads
 * every sign-up still on the topic and the copy catches up with the past too.
 */
@Component
public class UserEventsListener {

	private final StudentDirectoryService directory;

	public UserEventsListener(StudentDirectoryService directory) {
		this.directory = directory;
	}

	@KafkaListener(topics = EventTopics.USER_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (event.payload() instanceof UserRegistered user) {
			directory.save(event.eventId(), user);
		}
	}
}
