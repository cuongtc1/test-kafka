package com.eduflow.common.kafka;

import com.eduflow.contracts.EventEnvelope;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;

/**
 * The value deserializer every consumer uses:
 *
 * <pre>
 * spring.kafka.consumer.value-deserializer: com.eduflow.common.kafka.ErrorHandlingEventEnvelopeDeserializer
 * </pre>
 *
 * <p>
 * Without it, a message that {@link EventEnvelopeDeserializer} cannot read makes the consumer fail <em>before</em> the
 * listener is called, again and again on the same offset: the partition is stuck. Wrapped in an
 * {@link ErrorHandlingDeserializer}, the failure is handed to the error handler instead, which sends the record to the
 * Dead Letter Topic at once (retrying cannot fix bad bytes) and moves on.
 */
public class ErrorHandlingEventEnvelopeDeserializer extends ErrorHandlingDeserializer<EventEnvelope<?>> {

	public ErrorHandlingEventEnvelopeDeserializer() {
		super(new EventEnvelopeDeserializer());
	}
}
