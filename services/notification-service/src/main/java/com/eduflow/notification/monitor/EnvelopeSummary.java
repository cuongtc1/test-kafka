package com.eduflow.notification.monitor;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the type and id out of a raw record value, without turning it into an envelope: the monitor must also show
 * values that are not envelopes at all (a poison message on a DLT).
 */
@Component
class EnvelopeSummary {

	private final JsonMapper json;

	EnvelopeSummary(JsonMapper json) {
		this.json = json;
	}

	/** Both fields are {@code null} when the value is not an envelope. */
	Fields of(String value) {
		JsonNode envelope = parse(value);
		return new Fields(text(envelope, "type"), text(envelope, "eventId"));
	}

	record Fields(String type, String eventId) {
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
