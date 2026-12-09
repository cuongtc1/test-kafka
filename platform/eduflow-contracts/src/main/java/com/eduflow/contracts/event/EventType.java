package com.eduflow.contracts.event;

import com.eduflow.contracts.EventTopics;
import java.util.Arrays;

/**
 * The registry of all events: for each one, the name written on the wire, its current schema version, its payload
 * class and the topic it is published to.
 *
 * <p>
 * Producers use it to pick the topic ({@code EventType.of(payload).topic()}); the JSON deserializer (step 1.3) uses
 * {@link #fromTypeName(String)} to turn the {@code type} field of an incoming envelope back into the right payload
 * class.
 */
public enum EventType {

	USER_REGISTERED("UserRegistered", 1, UserRegistered.class, EventTopics.USER_EVENTS),

	COURSE_PUBLISHED("CoursePublished", 1, CoursePublished.class, EventTopics.COURSE_EVENTS),
	COURSE_UPDATED("CourseUpdated", 1, CourseUpdated.class, EventTopics.COURSE_EVENTS),
	SEAT_RESERVED("SeatReserved", 1, SeatReserved.class, EventTopics.COURSE_EVENTS),
	SEAT_REJECTED("SeatRejected", 1, SeatRejected.class, EventTopics.COURSE_EVENTS),

	ENROLLMENT_REQUESTED("EnrollmentRequested", 1, EnrollmentRequested.class, EventTopics.ENROLLMENT_EVENTS),
	ENROLLMENT_CONFIRMED("EnrollmentConfirmed", 1, EnrollmentConfirmed.class, EventTopics.ENROLLMENT_EVENTS),
	ENROLLMENT_CANCELLED("EnrollmentCancelled", 1, EnrollmentCancelled.class, EventTopics.ENROLLMENT_EVENTS),

	PAYMENT_COMPLETED("PaymentCompleted", 1, PaymentCompleted.class, EventTopics.PAYMENT_EVENTS),
	PAYMENT_FAILED("PaymentFailed", 1, PaymentFailed.class, EventTopics.PAYMENT_EVENTS);

	private final String typeName;
	private final int version;
	private final Class<? extends EventPayload> payloadClass;
	private final String topic;

	EventType(String typeName, int version, Class<? extends EventPayload> payloadClass, String topic) {
		this.typeName = typeName;
		this.version = version;
		this.payloadClass = payloadClass;
		this.topic = topic;
	}

	/** The event type of a payload. */
	public static EventType of(EventPayload payload) {
		return of(payload.getClass());
	}

	/** The event type of a payload class. */
	public static EventType of(Class<? extends EventPayload> payloadClass) {
		return Arrays.stream(values()).filter(type -> type.payloadClass == payloadClass).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("No EventType for " + payloadClass.getName()));
	}

	/** The event type named in the {@code type} field of an envelope, e.g. {@code "EnrollmentRequested"}. */
	public static EventType fromTypeName(String typeName) {
		return Arrays.stream(values()).filter(type -> type.typeName.equals(typeName)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown event type: " + typeName));
	}

	/** The name written in the envelope's {@code type} field: stable, readable in Kafka UI. */
	public String typeName() {
		return typeName;
	}

	/** The current schema version of the payload. Bumped only for a breaking change (with an ADR). */
	public int version() {
		return version;
	}

	public Class<? extends EventPayload> payloadClass() {
		return payloadClass;
	}

	public String topic() {
		return topic;
	}
}
