package com.eduflow.common.kafka;

import com.eduflow.contracts.EventEnvelope;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes an {@link EventEnvelope} as JSON. Kafka creates it from the class name, so a service only sets:
 *
 * <pre>
 * spring.kafka.producer.value-serializer: com.eduflow.common.kafka.EventEnvelopeSerializer
 * </pre>
 *
 * No Java type header is added: the envelope's {@code type} field is enough for any consumer, in any language.
 */
public class EventEnvelopeSerializer implements Serializer<EventEnvelope<?>> {

	private final JsonMapper mapper;

	public EventEnvelopeSerializer() {
		this(EventJsonMapper.create());
	}

	EventEnvelopeSerializer(JsonMapper mapper) {
		this.mapper = mapper;
	}

	@Override
	public byte[] serialize(String topic, EventEnvelope<?> envelope) {
		if (envelope == null) {
			return null;
		}
		try {
			return mapper.writeValueAsBytes(envelope);
		} catch (JacksonException e) {
			throw new SerializationException("Cannot write event " + envelope.eventId() + " for topic " + topic, e);
		}
	}
}
