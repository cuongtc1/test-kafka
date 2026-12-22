package com.eduflow.common.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.PaymentFailed;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

/**
 * Retry and Dead Letter Topic against a real broker. Needs Docker.
 *
 * <p>
 * {@code @DirtiesContext}: close the Spring context right after this class, before the container stops. Otherwise the
 * cached context keeps its listeners polling a broker that no longer exists, slowing down the tests that run next.
 */
@DirtiesContext
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
		"spring.kafka.producer.value-serializer=com.eduflow.common.kafka.EventEnvelopeSerializer",
		"spring.kafka.consumer.value-deserializer=com.eduflow.common.kafka.ErrorHandlingEventEnvelopeDeserializer",
		"spring.kafka.consumer.auto-offset-reset=earliest", "eduflow.kafka.retry.interval=100ms"})
class DeadLetterIntegrationTest {

	private static final String FAILING_REASON = "test.error.alwaysFails";
	private static final String DLT = EventTopics.dlt(EventTopics.PAYMENT_EVENTS);

	@Container
	@ServiceConnection
	static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_HEAP_OPTS",
			"-Xmx256m -Xms256m");

	@Autowired
	private KafkaTemplate<Object, Object> kafkaTemplate;

	@Autowired
	private RecordingListener listener;

	@Test
	void aHealthyEventIsProcessedOnce() throws Exception {
		var envelope = send(new PaymentFailed(UUID.randomUUID(), UUID.randomUUID(), "saga.error.paymentDeclined"));

		await().atMost(Duration.ofSeconds(30)).until(() -> listener.attemptsFor(envelope.key()) == 1);
	}

	@Test
	void aFailingEventIsRetriedThenSentToTheDeadLetterTopic(CapturedOutput output) throws Exception {
		var envelope = send(new PaymentFailed(UUID.randomUUID(), UUID.randomUUID(), FAILING_REASON));

		ConsumerRecord<String, byte[]> dead = awaitDeadLetter(envelope.key());

		assertThat(listener.attemptsFor(envelope.key())).as("1 try + 2 retries").isEqualTo(3);
		assertThat(new EventEnvelopeDeserializer().deserialize(DLT, dead.value())).isEqualTo(envelope);
		assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_MESSAGE)).contains("boom");
		assertThat(output.getOut().lines().filter(line -> line.contains("Attempt") && line.contains(envelope.key())))
				.as("each failed attempt, with its reason")
				.hasSize(3)
				.allMatch(line -> line.contains("boom"));
		awaitGaveUp(output, envelope.key());
	}

	@Test
	void aPoisonMessageGoesToTheDeadLetterTopicWithoutRetry(CapturedOutput output) {
		String key = UUID.randomUUID().toString();
		byte[] poison = "this is not an event".getBytes(StandardCharsets.UTF_8);
		try (var producer = new KafkaProducer<>(Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
				KAFKA.getBootstrapServers()), new StringSerializer(), new ByteArraySerializer())) {
			producer.send(new ProducerRecord<>(EventTopics.PAYMENT_EVENTS, key, poison));
		}

		ConsumerRecord<String, byte[]> dead = awaitDeadLetter(key);

		assertThat(dead.value()).as("original bytes kept").isEqualTo(poison);
		assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_FQCN)).endsWith("DeserializationException");
		assertThat(listener.attemptsFor(key)).as("listener never called").isZero();
		awaitGaveUp(output, key);
		assertThat(output.getOut().lines().filter(line -> line.contains("Attempt") && line.contains(key)))
				.as("one attempt, no retry")
				.hasSize(1);
	}

	/** Logged just after the record reached the DLT, so the test may be a little ahead of it. */
	private static void awaitGaveUp(CapturedOutput output, String key) {
		await().atMost(Duration.ofSeconds(5)).until(
				() -> output.getOut().lines().anyMatch(line -> line.contains("Gave up on") && line.contains(key)));
	}

	private EventEnvelope<PaymentFailed> send(PaymentFailed payload) throws Exception {
		var envelope = EventEnvelope.of(payload);
		kafkaTemplate.send(envelope.topic(), envelope.key(), envelope).get();
		return envelope;
	}

	private ConsumerRecord<String, byte[]> awaitDeadLetter(String key) {
		try (var consumer = new KafkaConsumer<>(Map.<String, Object>of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
				KAFKA.getBootstrapServers(), ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + key,
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new StringDeserializer(),
				new ByteArrayDeserializer())) {
			consumer.subscribe(List.of(DLT));
			List<ConsumerRecord<String, byte[]>> found = new CopyOnWriteArrayList<>();
			await().atMost(Duration.ofSeconds(30)).until(() -> {
				consumer.poll(Duration.ofMillis(200)).forEach(record -> {
					if (key.equals(record.key())) {
						found.add(record);
					}
				});
				return !found.isEmpty();
			});
			return found.getFirst();
		}
	}

	private static String header(ConsumerRecord<?, ?> record, String name) {
		return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
	}

	@SpringBootConfiguration
	@EnableAutoConfiguration
	@Import(RecordingListener.class)
	static class TestApp {
	}

	/** Records each delivery, and always fails for events whose reason is {@link #FAILING_REASON}. */
	static class RecordingListener {

		private final List<String> deliveries = new CopyOnWriteArrayList<>();

		@KafkaListener(topics = EventTopics.PAYMENT_EVENTS, groupId = "dlt-test")
		void on(EventEnvelope<?> envelope) {
			deliveries.add(envelope.key());
			if (envelope.payload() instanceof PaymentFailed failed && FAILING_REASON.equals(failed.reasonCode())) {
				throw new IllegalStateException("boom");
			}
		}

		long attemptsFor(String key) {
			return deliveries.stream().filter(key::equals).count();
		}
	}
}
