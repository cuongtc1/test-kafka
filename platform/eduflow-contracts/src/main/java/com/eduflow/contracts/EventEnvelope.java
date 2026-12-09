package com.eduflow.contracts;

import static java.util.Objects.requireNonNull;

import com.eduflow.contracts.event.EventPayload;
import com.eduflow.contracts.event.EventType;
import java.time.Instant;
import java.util.UUID;

/**
 * What every Kafka message value looks like: technical metadata around a business {@link EventPayload}.
 *
 * <pre>
 * {
 *   "eventId":    "7f0c...",             // unique per event: consumers use it to skip duplicates
 *   "type":       "EnrollmentRequested", // tells the consumer how to read the payload
 *   "version":    1,                     // schema version of the payload
 *   "occurredAt": "2026-12-09T08:15:30Z",
 *   "payload":    { "enrollmentId": "...", "courseId": "...", "studentId": "..." }
 * }
 * </pre>
 *
 * <p>
 * The {@code eventId} is created once, when the event is created. If the same event is sent again (a producer retry,
 * a replay), it keeps the same id, so an idempotent consumer can recognise it.
 *
 * @param <T>
 *            the payload type
 */
public record EventEnvelope<T extends EventPayload>(UUID eventId, String type, int version, Instant occurredAt,
		T payload) {

	public EventEnvelope {
		requireNonNull(eventId, "eventId");
		requireNonNull(type, "type");
		requireNonNull(occurredAt, "occurredAt");
		requireNonNull(payload, "payload");
		if (version < 1) {
			throw new IllegalArgumentException("version must be >= 1, was " + version);
		}
		String expectedType = EventType.of(payload).typeName();
		if (!type.equals(expectedType)) {
			throw new IllegalArgumentException("type " + type + " does not match payload " + expectedType);
		}
	}

	/** Wraps a new event: fresh id, current schema version, occurred now. */
	public static <T extends EventPayload> EventEnvelope<T> of(T payload) {
		EventType type = EventType.of(payload);
		return new EventEnvelope<>(UUID.randomUUID(), type.typeName(), type.version(), Instant.now(), payload);
	}

	/** The Kafka message key, taken from the payload. */
	public String key() {
		return payload.key();
	}

	/** The topic this event is published to. */
	public String topic() {
		return EventType.of(payload).topic();
	}
}
