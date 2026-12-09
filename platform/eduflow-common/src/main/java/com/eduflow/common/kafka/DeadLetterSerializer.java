package com.eduflow.common.kafka;

import com.eduflow.contracts.EventEnvelope;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Writes keys and values to a Dead Letter Topic. A failed record reaches the DLT in one of two shapes:
 * <ul>
 * <li>it was read fine but the listener kept failing: the key is a {@code String}, the value an
 * {@link EventEnvelope};</li>
 * <li>it could not even be read (poison message): Spring hands over the original {@code byte[]}, written unchanged so
 * the broken message can be inspected exactly as it was sent.</li>
 * </ul>
 */
public class DeadLetterSerializer implements Serializer<Object> {

	private final EventEnvelopeSerializer envelopeSerializer = new EventEnvelopeSerializer();

	@Override
	public byte[] serialize(String topic, Object data) {
		return switch (data) {
			case null -> null;
			case byte[] bytes -> bytes;
			case String text -> text.getBytes(StandardCharsets.UTF_8);
			case EventEnvelope<?> envelope -> envelopeSerializer.serialize(topic, envelope);
			default -> throw new SerializationException(
					"Cannot write a " + data.getClass().getName() + " to Dead Letter Topic " + topic);
		};
	}
}
