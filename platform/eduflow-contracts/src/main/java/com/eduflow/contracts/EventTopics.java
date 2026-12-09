package com.eduflow.contracts;

import java.util.List;

/**
 * The only place where Kafka topic names are written (AGENTS.md Rule 4). One topic per publishing service; the message
 * key of each topic is listed in {@code docs/architecture.md} section 4.
 *
 * <p>
 * The names are compile-time constants so they can be used in annotations:
 *
 * <pre>
 * &#64;KafkaListener(topics = EventTopics.ENROLLMENT_EVENTS)
 * </pre>
 */
public final class EventTopics {

	/** Published by user-service. Key: userId. */
	public static final String USER_EVENTS = "eduflow.user.events";

	/** Published by course-service. Key: courseId. */
	public static final String COURSE_EVENTS = "eduflow.course.events";

	/** Published by enrollment-service. Key: enrollmentId, so the events of one enrollment stay in order. */
	public static final String ENROLLMENT_EVENTS = "eduflow.enrollment.events";

	/** Published by payment-service. Key: enrollmentId. */
	public static final String PAYMENT_EVENTS = "eduflow.payment.events";

	/** Suffix of a Dead Letter Topic: messages that still fail after all retries end up in {@code <topic>.DLT}. */
	public static final String DLT_SUFFIX = ".DLT";

	/** Every business topic, in publishing-service order. Dead Letter Topics are not included. */
	public static final List<String> ALL = List.of(USER_EVENTS, COURSE_EVENTS, ENROLLMENT_EVENTS, PAYMENT_EVENTS);

	private EventTopics() {
	}

	/** Name of the Dead Letter Topic of {@code topic}, e.g. {@code eduflow.payment.events.DLT}. */
	public static String dlt(String topic) {
		if (!ALL.contains(topic)) {
			throw new IllegalArgumentException("Unknown topic: " + topic);
		}
		return topic + DLT_SUFFIX;
	}
}
