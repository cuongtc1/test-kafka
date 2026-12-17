package com.eduflow.notification.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.EnrollmentConfirmed;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.TestTokens;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The monitor's own consumer group and the live stream of SCR10. */
@IntegrationTest
class EventStreamTest {

	private static final Duration WAIT = Duration.ofSeconds(30);

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private ProducerFactory<Object, Object> producerFactory;

	@Autowired
	private KafkaListenerEndpointRegistry listeners;

	@Autowired
	private EventFeed feed;

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		// The monitor starts at the end of the log: send nothing before it owns all 8 topics x 3 partitions
		var monitor = listeners.getListenerContainer(MonitorListener.ID);
		await().atMost(WAIT).until(() -> monitor.getAssignedPartitions().size() == 24);
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void everyRecordReachesTheFeedWithItsPlaceInTheLog() throws Exception {
		var event = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
		kafka.send(event.topic(), event.key(), event).get();

		await().atMost(WAIT).untilAsserted(() -> assertThat(feed.recent())
				.anySatisfy(seen -> assertThat(seen.eventId()).isEqualTo(event.eventId().toString())));
		MonitoredEvent seen = feed.recent().stream()
				.filter(e -> event.eventId().toString().equals(e.eventId())).findFirst().orElseThrow();
		assertThat(seen.topic()).isEqualTo(EventTopics.ENROLLMENT_EVENTS);
		assertThat(seen.type()).isEqualTo("EnrollmentConfirmed");
		assertThat(seen.key()).isEqualTo(event.key());
		assertThat(seen.deadLetter()).isFalse();
		assertThat(seen.value()).contains("\"payload\"");
	}

	@Test
	void aPoisonMessageOnADltIsShownAsRawText() throws Exception {
		var text = new KafkaTemplate<>(producerFactory.copyWithConfigurationOverride(
				Map.of(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class)));
		String poison = "not json " + UUID.randomUUID();
		text.send(EventTopics.dlt(EventTopics.PAYMENT_EVENTS), "some-key", poison).get();

		await().atMost(WAIT).untilAsserted(() -> assertThat(feed.recent()).anySatisfy(seen -> {
			assertThat(seen.value()).isEqualTo(poison);
			assertThat(seen.deadLetter()).isTrue();
			assertThat(seen.type()).isNull();
		}));
	}

	@Test
	void anAdminGetsTheRecentEventsThenTheNewOnes() throws Exception {
		var before = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
		kafka.send(before.topic(), before.key(), before).get();
		await().atMost(WAIT).until(() -> feed.recent().stream().anyMatch(e -> before.eventId().toString().equals(e.eventId())));

		MockHttpServletResponse response = mvc
				.perform(get("/api/admin/events/stream").header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(request().asyncStarted()).andReturn().getResponse();
		assertThat(response.getContentAsString()).contains("event:event").contains(before.eventId().toString());

		var after = EventEnvelope.of(new EnrollmentConfirmed(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
		kafka.send(after.topic(), after.key(), after).get();
		await().atMost(WAIT).until(() -> response.getContentAsString().contains(after.eventId().toString()));
	}

	@Test
	void onlyAdminsMayWatch() throws Exception {
		mvc.perform(get("/api/admin/events/stream")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/admin/events/stream").header(HttpHeaders.AUTHORIZATION,
				tokens.student(UUID.randomUUID()))).andExpect(status().isForbidden());
	}
}
