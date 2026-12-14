package com.eduflow.user.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.kafka.EventEnvelopeDeserializer;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.user.IntegrationTest;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import com.eduflow.user.auth.RegisterRequest;
import com.eduflow.user.auth.RegistrationService;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;

/**
 * A sign-up reaches the {@code eduflow.user.events} topic of a real broker through the outbox, read back by a plain
 * consumer.
 */
@IntegrationTest
class UserRegisteredPublishingTest {

	@Autowired
	private RegistrationService registration;

	@Autowired
	private UserAccountRepository accounts;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private KafkaContainer kafka;

	@Test
	void aCommittedSignUpIsPublishedWithTheUserIdAsKey() {
		UserAccount account = registration.register(new RegisterRequest("Hoa Dang", "hoa.dang@example.com", "Secret123"));

		List<ConsumerRecord<String, EventEnvelope<?>>> records = readUserEvents(account.getId(), Duration.ofSeconds(15));

		assertThat(records).hasSize(1);
		EventEnvelope<?> event = records.getFirst().value();
		assertThat(event.type()).isEqualTo("UserRegistered");
		assertThat(event.version()).isEqualTo(1);
		assertThat(event.payload()).isEqualTo(new UserRegistered(account.getId(), "hoa.dang@example.com", "Hoa Dang"));
	}

	@Test
	void aRolledBackSignUpPublishesNothing() {
		UserAccount account = transaction.execute(status -> {
			UserAccount saved = registration.register(new RegisterRequest("Ghost", "ghost@example.com", "Secret123"));
			status.setRollbackOnly(); // something later in the same transaction failed
			return saved;
		});

		assertThat(accounts.findById(account.getId())).isEmpty();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE message_key = ?", Integer.class,
				account.getId().toString())).as("the outbox row was rolled back with the account").isZero();
		assertThat(readUserEvents(account.getId(), Duration.ofSeconds(3))).isEmpty();
	}

	/** Reads the topic from the beginning with a fresh consumer group, keeping the records of one user. */
	private List<ConsumerRecord<String, EventEnvelope<?>>> readUserEvents(UUID userId, Duration timeout) {
		Map<String, Object> config = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
				ConsumerConfig.GROUP_ID_CONFIG, "test-reader-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
		List<ConsumerRecord<String, EventEnvelope<?>>> found = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new EventEnvelopeDeserializer())) {
			consumer.subscribe(List.of(EventTopics.USER_EVENTS));
			long deadline = System.nanoTime() + timeout.toNanos();
			while (found.isEmpty() && System.nanoTime() < deadline) {
				consumer.poll(Duration.ofMillis(200)).forEach(record -> {
					if (userId.toString().equals(record.key())) {
						found.add(record);
					}
				});
			}
		}
		return found;
	}
}
