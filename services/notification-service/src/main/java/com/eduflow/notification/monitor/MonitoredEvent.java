package com.eduflow.notification.monitor;

import java.time.Instant;

/**
 * One Kafka record as the monitor (SCR10) shows it: where it sits in the log, and what it says.
 *
 * @param type the envelope's event type, e.g. {@code EnrollmentRequested}; {@code null} when the value is not an
 *        envelope (a poison message on a DLT)
 * @param eventId the envelope's id, or {@code null} like {@code type}
 * @param timestamp when the producer wrote the record (the Kafka record timestamp)
 * @param value the raw value, as sent: the page pretty-prints it when it is JSON
 */
public record MonitoredEvent(String topic, int partition, long offset, String key, String type, String eventId,
		Instant timestamp, boolean deadLetter, String value) {
}
