package com.eduflow.notification.monitor;

import com.eduflow.contracts.EventTopics;
import java.util.ArrayList;
import java.util.List;

/** The topics the monitor watches: every business topic and its Dead Letter Topic. */
public final class MonitorTopics {

	private MonitorTopics() {
	}

	/** Business topics first, then their DLTs. Used in a {@code @KafkaListener} SpEL expression. */
	public static List<String> all() {
		List<String> topics = new ArrayList<>(EventTopics.ALL);
		EventTopics.ALL.forEach(topic -> topics.add(EventTopics.dlt(topic)));
		return List.copyOf(topics);
	}

	public static List<String> deadLetterTopics() {
		return EventTopics.ALL.stream().map(EventTopics::dlt).toList();
	}

	public static boolean isDeadLetter(String topic) {
		return topic.endsWith(EventTopics.DLT_SUFFIX);
	}
}
