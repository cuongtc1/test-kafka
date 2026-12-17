package com.eduflow.notification.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.SeatReserved;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.TestTokens;
import com.eduflow.notification.monitor.ConsumerLagService.GroupLag;
import com.eduflow.notification.monitor.ConsumerLagService.PartitionLag;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** 🧠 Consumer lag = end offset - committed offset, per group and partition. */
@IntegrationTest
class ConsumerLagTest {

	@Autowired
	private KafkaTemplate<Object, Object> kafka;

	@Autowired
	private Admin admin;

	@Autowired
	private ConsumerLagService lagService;

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Test
	void aGroupThatStoppedReadingFallsBehind() throws Exception {
		// A group that read up to a record and then stopped (like a crashed service): it committed that record's offset
		UUID courseId = UUID.randomUUID();
		RecordMetadata first = send(courseId);
		var partition = new TopicPartition(first.topic(), first.partition());
		String group = "lag-test-" + UUID.randomUUID();
		admin.alterConsumerGroupOffsets(group, Map.of(partition, new OffsetAndMetadata(first.offset()))).all().get();

		send(courseId); // same key, same partition: one more record it has not read

		GroupLag lag = lagService.lag().stream().filter(g -> g.groupId().equals(group)).findFirst().orElseThrow();
		assertThat(lag.state()).isEqualTo("EMPTY"); // no member is reading
		assertThat(lag.members()).isZero();
		PartitionLag seen = lag.topics().getFirst().partitions().getFirst();
		assertThat(lag.topics().getFirst().topic()).isEqualTo(EventTopics.COURSE_EVENTS);
		assertThat(seen.partition()).isEqualTo(first.partition());
		assertThat(seen.committed()).isEqualTo(first.offset());
		assertThat(seen.lag()).isEqualTo(seen.end() - first.offset()).isGreaterThanOrEqualTo(2);
		assertThat(lag.lag()).isEqualTo(seen.lag());
	}

	@Test
	void theServiceGroupIsListedButNotTheMonitorGroups() {
		send(UUID.randomUUID());

		assertThat(lagService.lag()).extracting(GroupLag::groupId).contains("notification-service")
				.noneMatch(id -> id.startsWith(MonitorListener.GROUP_PREFIX));
	}

	@Test
	void onlyAdminsMaySeeTheLag() throws Exception {
		MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		TestTokens tokens = new TestTokens(security);
		String path = "/api/admin/kafka/consumer-lag";

		mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isOk());
		mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, tokens.student(UUID.randomUUID())))
				.andExpect(status().isForbidden());
	}

	/** SeatReserved: on the course topic (key: courseId), and ignored by this service's listeners. */
	private RecordMetadata send(UUID courseId) {
		var event = EventEnvelope
				.of(new SeatReserved(UUID.randomUUID(), courseId, UUID.randomUUID(), BigDecimal.TEN));
		try {
			return kafka.send(event.topic(), event.key(), event).get().getRecordMetadata();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}
}
