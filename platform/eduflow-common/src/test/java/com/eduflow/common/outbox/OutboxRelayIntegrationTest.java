package com.eduflow.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eduflow.common.kafka.EventEnvelopeDeserializer;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.contracts.event.EnrollmentRequested;
import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The relay against a real PostgreSQL and a real broker. Needs Docker. */
@Testcontainers
class OutboxRelayIntegrationTest {

	@Container
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

	@Container
	static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_HEAP_OPTS",
			"-Xmx256m -Xms256m");

	private static final EduflowOutboxProperties PROPERTIES = new EduflowOutboxProperties(true,
			Duration.ofMillis(100), 100, Duration.ofSeconds(5), Duration.ofDays(7), Duration.ofHours(1));

	private static DataSource dataSource;
	private static JdbcTemplate jdbc;
	private static TransactionTemplate transaction;
	private static OutboxWriter writer;
	private static OutboxRelay relay;

	@BeforeAll
	static void setUp() {
		dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
				POSTGRES.getPassword());
		Flyway.configure().dataSource(dataSource).load().migrate(); // V0_1 and V0_2 from eduflow-common
		jdbc = new JdbcTemplate(dataSource);
		transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
		writer = new OutboxWriter(jdbc, Clock.systemUTC());
		relay = relayTo(KAFKA.getBootstrapServers());
	}

	@BeforeEach
	void emptyTheOutbox() {
		jdbc.update("DELETE FROM outbox_event");
	}

	@Test
	void publishesPendingEventsInOrderAndMarksThemPublished() {
		UUID enrollmentId = UUID.randomUUID();
		UUID courseId = UUID.randomUUID();
		UUID studentId = UUID.randomUUID();
		List<EventEnvelope<?>> saved = transaction.execute(status -> List.of(
				writer.add(new EnrollmentRequested(enrollmentId, courseId, studentId)),
				writer.add(new EnrollmentConfirmed(enrollmentId, courseId, studentId)),
				writer.add(new EnrollmentCancelled(enrollmentId, courseId, studentId, "saga.error.test"))));

		assertThat(relay.relayPending()).isEqualTo(3);
		assertThat(relay.relayPending()).as("nothing left to send").isZero();

		assertThat(count("SELECT count(*) FROM outbox_event WHERE published_at IS NOT NULL AND attempts = 1"))
				.isEqualTo(3);
		assertThat(consume(enrollmentId.toString(), 3)).as("same events, same ids, same order")
				.containsExactlyElementsOf(saved);
	}

	@Test
	void aFailedSendKeepsTheEventPendingAndStopsTheBatch() {
		UUID enrollmentId = UUID.randomUUID();
		transaction.executeWithoutResult(status -> {
			writer.add(new EnrollmentRequested(enrollmentId, UUID.randomUUID(), UUID.randomUUID()));
			writer.add(new EnrollmentConfirmed(enrollmentId, UUID.randomUUID(), UUID.randomUUID()));
		});

		assertThat(relayTo("localhost:1").relayPending()).as("no broker there").isZero();

		assertThat(count("SELECT count(*) FROM outbox_event WHERE published_at IS NULL")).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM outbox_event WHERE attempts = 1 AND last_error IS NOT NULL"))
				.as("only the first row was tried").isOne();

		assertThat(relay.relayPending()).as("the broker is back").isEqualTo(2);
		assertThat(consume(enrollmentId.toString(), 2)).extracting(EventEnvelope::type)
				.containsExactly("EnrollmentRequested", "EnrollmentConfirmed");
	}

	@Test
	void onlyOneRelayWorksAtATime() throws Exception {
		transaction.executeWithoutResult(
				status -> writer.add(new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())));

		try (Connection otherInstance = dataSource.getConnection()) {
			otherInstance.setAutoCommit(false);
			otherInstance.createStatement().execute("SELECT pg_advisory_xact_lock(" + OutboxRelay.LOCK_ID + ")");

			assertThat(relay.relayPending()).as("the other instance holds the lock").isZero();
			otherInstance.rollback(); // releases the lock
		}

		assertThat(relay.relayPending()).isOne();
	}

	@Test
	void theBackgroundThreadPublishesWithoutBeingAsked() {
		UUID enrollmentId = UUID.randomUUID();
		relay.start();
		try {
			transaction.executeWithoutResult(
					status -> writer.add(new EnrollmentRequested(enrollmentId, UUID.randomUUID(), UUID.randomUUID())));

			await().atMost(Duration.ofSeconds(10))
					.until(() -> count("SELECT count(*) FROM outbox_event WHERE published_at IS NOT NULL") == 1);
		}
		finally {
			relay.stop();
		}
		assertThat(consume(enrollmentId.toString(), 1)).hasSize(1);
	}

	@Test
	void deletesOnlyPublishedRowsOlderThanTheRetention() {
		transaction.executeWithoutResult(status -> {
			for (int i = 0; i < 3; i++) {
				writer.add(new EnrollmentRequested(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
			}
		});
		jdbc.update("""
				UPDATE outbox_event SET published_at = now() - CASE
					WHEN id = (SELECT min(id) FROM outbox_event) THEN interval '8 days' ELSE interval '1 day' END
				WHERE id < (SELECT max(id) FROM outbox_event)
				""");

		assertThat(relay.deletePublished()).isOne();
		assertThat(count("SELECT count(*) FROM outbox_event WHERE published_at IS NOT NULL")).isOne();
		assertThat(count("SELECT count(*) FROM outbox_event WHERE published_at IS NULL")).as("never deleted").isOne();
	}

	private static OutboxRelay relayTo(String bootstrapServers) {
		var kafka = new KafkaTemplate<String, String>(new DefaultKafkaProducerFactory<>(Map.of(
				ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers, ProducerConfig.MAX_BLOCK_MS_CONFIG, 1000,
				ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
				ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class)));
		return new OutboxRelay(jdbc, transaction, kafka, PROPERTIES, Clock.systemUTC());
	}

	private static int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

	/** Reads the enrollment topic from the start and keeps the envelopes with this key, in partition order. */
	private static List<EventEnvelope<?>> consume(String key, int expected) {
		var deserializer = new EventEnvelopeDeserializer();
		List<EventEnvelope<?>> found = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(Map.<String, Object>of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
				KAFKA.getBootstrapServers(), ConsumerConfig.GROUP_ID_CONFIG, "outbox-test-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new StringDeserializer(),
				new ByteArrayDeserializer())) {
			consumer.subscribe(List.of(EventTopics.ENROLLMENT_EVENTS));
			await().atMost(Duration.ofSeconds(30)).until(() -> {
				for (ConsumerRecord<String, byte[]> record : consumer.poll(Duration.ofMillis(200))) {
					if (key.equals(record.key())) {
						found.add(deserializer.deserialize(record.topic(), record.value()));
					}
				}
				return found.size() >= expected;
			});
		}
		return found;
	}
}
