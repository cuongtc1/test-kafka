package com.eduflow.notification.monitor;

import java.time.Instant;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads every topic for the monitor, in a consumer group of its own.
 *
 * <p>
 * Why not the {@code notification-service} group? Inside one group each partition is read by one consumer only: a
 * monitor joining it would <em>take</em> records away from the email and notification listeners. A different group
 * gets its own copy of every record, with its own offsets. The group id is random per instance, so two running
 * instances each see everything too, and it starts at the end of the log ({@code latest}): the monitor shows what
 * happens from now on, not the whole history.
 *
 * <p>
 * Values are read as plain text, not as envelopes: a poison message must be shown, not fail here. This listener never
 * throws, so the shared error handler never sends one of its records to a DLT.
 */
@Component
public class MonitorListener {

	static final String ID = "event-monitor";

	/** Every monitor group starts with this; the consumer lag table leaves them out. */
	static final String GROUP_PREFIX = "notification-monitor-";

	private final EventFeed feed;
	private final JsonMapper json;

	public MonitorListener(EventFeed feed, JsonMapper json) {
		this.feed = feed;
		this.json = json;
	}

	@KafkaListener(id = ID, topics = "#{T(com.eduflow.notification.monitor.MonitorTopics).all()}",
			groupId = GROUP_PREFIX + "#{T(java.util.UUID).randomUUID()}", concurrency = "1",
			properties = { "auto.offset.reset=latest",
					"value.deserializer=org.apache.kafka.common.serialization.StringDeserializer" })
	public void on(ConsumerRecord<String, String> record) {
		JsonNode envelope = parse(record.value());
		feed.add(new MonitoredEvent(record.topic(), record.partition(), record.offset(), record.key(),
				text(envelope, "type"), text(envelope, "eventId"), Instant.ofEpochMilli(record.timestamp()),
				MonitorTopics.isDeadLetter(record.topic()), record.value()));
	}

	/** {@code null} when the value is not JSON: it is still shown, as raw text. */
	private JsonNode parse(String value) {
		if (value == null) {
			return null;
		}
		try {
			return json.readTree(value);
		}
		catch (JacksonException ex) {
			return null;
		}
	}

	private static String text(JsonNode envelope, String field) {
		if (envelope == null || !envelope.path(field).isString()) {
			return null;
		}
		return envelope.path(field).asString();
	}
}
