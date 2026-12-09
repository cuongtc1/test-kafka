package com.eduflow.common.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.PaymentFailed;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;

class DeadLetterSerializerTest {

	private static final String DLT = "eduflow.payment.events.DLT";

	private final DeadLetterSerializer serializer = new DeadLetterSerializer();

	@Test
	void keepsTheBytesOfAPoisonMessageUnchanged() {
		byte[] original = "not json".getBytes(StandardCharsets.UTF_8);

		assertThat(serializer.serialize(DLT, original)).isSameAs(original);
	}

	@Test
	void writesKeysAndEnvelopes() {
		var envelope = EventEnvelope
				.of(new PaymentFailed(UUID.randomUUID(), UUID.randomUUID(), "saga.error.paymentDeclined"));

		assertThat(serializer.serialize(DLT, "key-1")).asString(StandardCharsets.UTF_8).isEqualTo("key-1");
		assertThat(new EventEnvelopeDeserializer().deserialize(DLT, serializer.serialize(DLT, envelope)))
				.isEqualTo(envelope);
		assertThat(serializer.serialize(DLT, null)).isNull();
	}

	@Test
	void refusesAnythingElse() {
		assertThatThrownBy(() -> serializer.serialize(DLT, 42)).isInstanceOf(SerializationException.class);
	}
}
