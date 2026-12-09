package com.eduflow.common.kafka;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EventPayload;
import com.eduflow.contracts.event.EventType;
import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads an {@link EventEnvelope} from JSON in two passes: first the envelope with the payload kept as a raw JSON tree,
 * then the payload, converted to the class that {@link EventType#fromTypeName(String)} names for the {@code type}
 * field.
 *
 * <p>
 * A message that cannot be read (bad JSON, unknown type, missing field) raises a {@link SerializationException}. Such a
 * "poison message" would fail on every retry; step 1.3b wraps this class in an {@code ErrorHandlingDeserializer} so it
 * goes straight to the Dead Letter Topic instead of blocking the partition.
 *
 * <p>
 * The {@code version} is passed through as received: a consumer that only knows version 1 can check it.
 */
public class EventEnvelopeDeserializer implements Deserializer<EventEnvelope<?>> {

	private final JsonMapper mapper;

	public EventEnvelopeDeserializer() {
		this(EventJsonMapper.create());
	}

	EventEnvelopeDeserializer(JsonMapper mapper) {
		this.mapper = mapper;
	}

	@Override
	public EventEnvelope<?> deserialize(String topic, byte[] data) {
		if (data == null) {
			return null;
		}
		try {
			RawEnvelope raw = mapper.readValue(data, RawEnvelope.class);
			EventType type = EventType.fromTypeName(raw.type());
			if (raw.payload() == null) {
				throw new IllegalArgumentException("Missing payload");
			}
			EventPayload payload = mapper.treeToValue(raw.payload(), type.payloadClass());
			return new EventEnvelope<>(raw.eventId(), raw.type(), raw.version(), raw.occurredAt(), payload);
		} catch (JacksonException | IllegalArgumentException | NullPointerException e) {
			throw new SerializationException("Cannot read an event envelope from topic " + topic, e);
		}
	}

	/** The envelope as it is on the wire, before we know which class the payload is. */
	private record RawEnvelope(UUID eventId, String type, int version, Instant occurredAt, JsonNode payload) {
	}
}
