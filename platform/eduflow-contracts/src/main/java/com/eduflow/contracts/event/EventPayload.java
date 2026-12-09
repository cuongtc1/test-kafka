package com.eduflow.contracts.event;

/**
 * The business content of an event: what happened, carried inside an {@link com.eduflow.contracts.EventEnvelope}.
 *
 * <p>
 * The interface is {@code sealed}: the compiler knows every event, so a consumer that handles all of them can use an
 * exhaustive {@code switch} and gets a compile error when a new event is added. Each payload maps to exactly one
 * {@link EventType}.
 *
 * <p>
 * Evolution rule (AGENTS.md Rule 4): a payload may only gain optional fields. Renaming or removing a field means a new
 * {@link EventType#version()} and an ADR.
 */
public sealed interface EventPayload
		permits UserRegistered, CoursePublished, CourseUpdated, SeatReserved, SeatRejected, EnrollmentRequested,
		EnrollmentConfirmed, EnrollmentCancelled, PaymentCompleted, PaymentFailed {

	/**
	 * The Kafka message key: the id of the root entity this event is about. Kafka sends every message with the same key
	 * to the same partition, so events about one entity are consumed in the order they were published.
	 */
	String key();
}
