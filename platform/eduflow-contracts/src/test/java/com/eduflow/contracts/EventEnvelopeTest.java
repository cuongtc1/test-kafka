package com.eduflow.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.eduflow.contracts.event.EnrollmentRequested;
import com.eduflow.contracts.event.PaymentFailed;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventEnvelopeTest {

	private final EnrollmentRequested payload = new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(),
			UUID.randomUUID());

	@Test
	void ofFillsTheMetadataFromTheEventType() {
		Instant before = Instant.now();

		EventEnvelope<EnrollmentRequested> envelope = EventEnvelope.of(payload);

		assertThat(envelope.eventId()).isNotNull();
		assertThat(envelope.type()).isEqualTo("EnrollmentRequested");
		assertThat(envelope.version()).isEqualTo(1);
		assertThat(envelope.occurredAt()).isBetween(before, Instant.now());
		assertThat(envelope.payload()).isSameAs(payload);
	}

	@Test
	void everyNewEventGetsItsOwnId() {
		assertThat(EventEnvelope.of(payload).eventId()).isNotEqualTo(EventEnvelope.of(payload).eventId());
	}

	@Test
	void keyAndTopicComeFromThePayload() {
		EventEnvelope<EnrollmentRequested> envelope = EventEnvelope.of(payload);

		assertThat(envelope.key()).isEqualTo(payload.enrollmentId().toString());
		assertThat(envelope.topic()).isEqualTo(EventTopics.ENROLLMENT_EVENTS);
	}

	@Test
	void rejectsATypeThatDoesNotMatchThePayload() {
		assertThatIllegalArgumentException().isThrownBy(
				() -> new EventEnvelope<>(UUID.randomUUID(), "PaymentFailed", 1, Instant.now(), payload));
	}

	@Test
	void rejectsAVersionBelowOne() {
		var failed = new PaymentFailed(UUID.randomUUID(), UUID.randomUUID(), "saga.error.paymentDeclined");

		assertThatIllegalArgumentException()
				.isThrownBy(() -> new EventEnvelope<>(UUID.randomUUID(), "PaymentFailed", 0, Instant.now(), failed));
	}
}
