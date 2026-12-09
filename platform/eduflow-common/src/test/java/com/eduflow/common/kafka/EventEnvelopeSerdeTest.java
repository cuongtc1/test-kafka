package com.eduflow.common.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.CourseUpdated;
import com.eduflow.contracts.event.EnrollmentRequested;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EventEnvelopeSerdeTest {

	private static final String TOPIC = EventTopics.ENROLLMENT_EVENTS;

	private final EventEnvelopeSerializer serializer = new EventEnvelopeSerializer();
	private final EventEnvelopeDeserializer deserializer = new EventEnvelopeDeserializer();

	@Test
	void roundTripKeepsEveryField() {
		var envelope = EventEnvelope.of(new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

		EventEnvelope<?> read = deserializer.deserialize(TOPIC, serializer.serialize(TOPIC, envelope));

		assertThat(read).isEqualTo(envelope);
	}

	@Test
	void roundTripKeepsDecimalsAndBooleans() {
		var payload = new CourseUpdated(UUID.randomUUID(), "Kafka in practice", new BigDecimal("19.90"), 30, false);

		EventEnvelope<?> read = deserializer.deserialize(TOPIC, serializer.serialize(TOPIC, EventEnvelope.of(payload)));

		var course = (CourseUpdated) read.payload();
		assertThat(course.price()).isEqualByComparingTo("19.90");
		assertThat(course.published()).isFalse();
	}

	@Test
	void jsonHasOnlyTheEnvelopeFieldsAndAReadableDate() {
		var envelope = EventEnvelope.of(new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

		JsonNode json = JsonMapper.builder().build().readTree(serializer.serialize(TOPIC, envelope));

		assertThat(json.propertyNames()).containsExactlyInAnyOrder("eventId", "type", "version", "occurredAt",
				"payload");
		assertThat(json.get("type").stringValue()).isEqualTo("EnrollmentRequested");
		assertThat(json.get("occurredAt").isString()).as("ISO-8601 text, not a number").isTrue();
		assertThat(json.get("payload").propertyNames()).as("key() is not a JSON field")
				.containsExactlyInAnyOrder("enrollmentId", "courseId", "studentId");
	}

	@Test
	void ignoresFieldsAddedByANewerProducer() {
		String json = """
				{"eventId":"%s","type":"EnrollmentRequested","version":1,"occurredAt":"2026-12-09T08:15:30Z",
				"traceId":"abc",
				"payload":{"enrollmentId":"%s","courseId":"%s","studentId":"%s","couponCode":"NEW"}}
				""".formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

		EventEnvelope<?> read = deserializer.deserialize(TOPIC, json.getBytes(StandardCharsets.UTF_8));

		assertThat(read.payload()).isInstanceOf(EnrollmentRequested.class);
	}

	@Test
	void rejectsUnreadableMessages() {
		assertUnreadable("not json at all");
		assertUnreadable("""
				{"eventId":"%s","type":"SomethingHappened","version":1,"occurredAt":"2026-12-09T08:15:30Z","payload":{}}
				""".formatted(UUID.randomUUID()));
		assertUnreadable("""
				{"eventId":"%s","type":"EnrollmentRequested","version":1,"occurredAt":"2026-12-09T08:15:30Z"}
				""".formatted(UUID.randomUUID()));
		assertUnreadable("""
				{"eventId":"%s","type":"EnrollmentRequested","version":1,"occurredAt":"2026-12-09T08:15:30Z",
				"payload":{"enrollmentId":"%s"}}
				""".formatted(UUID.randomUUID(), UUID.randomUUID()));
	}

	@Test
	void nullStaysNull() {
		assertThat(serializer.serialize(TOPIC, null)).isNull();
		assertThat(deserializer.deserialize(TOPIC, null)).isNull();
	}

	private void assertUnreadable(String json) {
		assertThatThrownBy(() -> deserializer.deserialize(TOPIC, json.getBytes(StandardCharsets.UTF_8)))
				.as(json).isInstanceOf(SerializationException.class);
	}
}
