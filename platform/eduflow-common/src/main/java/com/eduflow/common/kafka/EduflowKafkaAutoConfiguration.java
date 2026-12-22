package com.eduflow.common.kafka;

import com.eduflow.contracts.EventTopics;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka error handling shared by every service (AGENTS.md Rule 5: bounded retry, then DLT, never swallow).
 *
 * <p>
 * Spring Boot plugs the {@link CommonErrorHandler} bean below into every {@code @KafkaListener}. When a listener
 * throws, the record is retried {@code eduflow.kafka.retry.max-attempts} times in total; if it still fails, it is
 * published to {@code <topic>.DLT} on the same partition, with headers describing the exception, and the consumer
 * moves on to the next record. Unreadable records skip the retries (see
 * {@link ErrorHandlingEventEnvelopeDeserializer}).
 */
@AutoConfiguration
@ConditionalOnClass(KafkaTemplate.class)
@EnableConfigurationProperties(EduflowKafkaProperties.class)
public class EduflowKafkaAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean(CommonErrorHandler.class)
	public DefaultErrorHandler eduflowKafkaErrorHandler(ProducerFactory<Object, Object> producerFactory,
			EduflowKafkaProperties properties) {
		// Same connection settings as the service's producer, but able to write the raw bytes of a poison message.
		// Not a bean on purpose: a second KafkaTemplate bean would stop Spring Boot from creating the default one.
		var deadLetterTemplate = new KafkaTemplate<>(producerFactory.copyWithConfigurationOverride(
				Map.of(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, DeadLetterSerializer.class,
						ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, DeadLetterSerializer.class)));

		var recoverer = new DeadLetterPublishingRecoverer(deadLetterTemplate,
				(record, exception) -> new TopicPartition(EventTopics.dlt(record.topic()), record.partition()));

		var retry = properties.retry();
		var errorHandler = new DefaultErrorHandler(recoverer,
				new FixedBackOff(retry.interval().toMillis(), retry.maxAttempts() - 1L));
		errorHandler.setRetryListeners(new FailedDeliveryLogger(retry.maxAttempts()));
		return errorHandler;
	}

	/** Creates the business topics and their DLTs at startup (the broker refuses to auto-create topics). */
	@Bean
	@ConditionalOnProperty(name = "eduflow.kafka.topics.create", matchIfMissing = true)
	public KafkaAdmin.NewTopics eduflowTopics(EduflowKafkaProperties properties) {
		return new KafkaAdmin.NewTopics(newTopics(properties.topics()).toArray(NewTopic[]::new));
	}

	/** Each business topic and its DLT, with the same partition count so a failed record keeps its partition. */
	static List<NewTopic> newTopics(EduflowKafkaProperties.Topics settings) {
		List<NewTopic> topics = new ArrayList<>();
		for (String topic : EventTopics.ALL) {
			topics.add(new NewTopic(topic, settings.partitions(), settings.replicas()));
			topics.add(new NewTopic(EventTopics.dlt(topic), settings.partitions(), settings.replicas()));
		}
		return topics;
	}
}
