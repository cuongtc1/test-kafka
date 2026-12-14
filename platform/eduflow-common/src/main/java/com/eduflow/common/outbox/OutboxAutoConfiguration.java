package com.eduflow.common.outbox;

import java.time.Clock;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Registers the outbox in every service that has a database. The {@code outbox_event} table comes with the shared
 * Flyway migration {@code V0_2}.
 */
@AutoConfiguration(afterName = { "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration",
		"org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration" })
@ConditionalOnClass({ JdbcTemplate.class, KafkaTemplate.class })
@EnableConfigurationProperties(EduflowOutboxProperties.class)
public class OutboxAutoConfiguration {

	@Bean
	@ConditionalOnBean(JdbcTemplate.class)
	@ConditionalOnMissingBean
	public OutboxWriter outboxWriter(JdbcTemplate jdbcTemplate, Clock clock) {
		return new OutboxWriter(jdbcTemplate, clock);
	}

	@Bean
	@ConditionalOnBean({ JdbcTemplate.class, ProducerFactory.class })
	@ConditionalOnMissingBean
	@ConditionalOnProperty(name = "eduflow.outbox.relay-enabled", matchIfMissing = true)
	public OutboxRelay outboxRelay(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager,
			ProducerFactory<Object, Object> producerFactory, EduflowOutboxProperties properties, Clock clock) {
		// Not a bean, so Spring Boot still creates the service's own KafkaTemplate
		var kafka = new KafkaTemplate<>(textProducerFactory(producerFactory));
		return new OutboxRelay(jdbcTemplate, new TransactionTemplate(transactionManager), kafka, properties, clock);
	}

	/**
	 * The rows already hold the envelope as JSON text: send it as is, with the service's other producer settings
	 * (acks=all, idempotence).
	 */
	@SuppressWarnings("unchecked") // the copy writes keys and values with StringSerializer
	private static ProducerFactory<String, String> textProducerFactory(ProducerFactory<Object, Object> factory) {
		Object copy = factory.copyWithConfigurationOverride(
				Map.of(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
						ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
		return (ProducerFactory<String, String>) copy;
	}
}
