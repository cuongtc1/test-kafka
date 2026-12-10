package com.eduflow.user;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The real PostgreSQL and Kafka every integration test runs against, declared as beans: Spring starts them with the
 * context and stops them when it closes, and {@link ServiceConnection} points the datasource and Kafka clients at them.
 *
 * <p>
 * Every test class annotated with {@link IntegrationTest} has the same configuration, so Spring reuses one cached
 * context, and with it one pair of containers, for all of them. Tests therefore share data: each one uses its own
 * emails and never assumes an empty table.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:18.7-alpine");
	}

	@Bean
	@ServiceConnection
	KafkaContainer kafka() {
		// The dev machine is modest: a 256 MB heap is plenty for a test broker
		return new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_HEAP_OPTS", "-Xmx256m -Xms256m");
	}
}
