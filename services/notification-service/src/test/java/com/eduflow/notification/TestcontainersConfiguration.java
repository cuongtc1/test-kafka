package com.eduflow.notification;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The real PostgreSQL, Kafka and Mailpit every integration test runs against, declared as beans: Spring starts them
 * with the context and stops them when it closes. {@link ServiceConnection} points the datasource and Kafka clients at
 * the first two; Mailpit has no service connection, so {@link #mailpitProperties} sets {@code spring.mail.*}.
 *
 * <p>
 * Every test class annotated with {@link IntegrationTest} shares one context, so tests share data and one inbox: never
 * assume the inbox only holds the mail of the current test.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	/** The same image as infra/docker-compose.yml. */
	static final String MAILPIT_IMAGE = "axllent/mailpit:v1.34.1";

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

	/** SMTP on 1025, and an HTTP API on 8025 that tests use to read what was sent ({@link Mailpit}). */
	@Bean
	GenericContainer<?> mailpit() {
		return new GenericContainer<>(MAILPIT_IMAGE).withExposedPorts(1025, 8025);
	}

	/** The test inbox: what the service sent, read through Mailpit's API. */
	@Bean
	Mailpit mailpitInbox(@Qualifier("mailpit") GenericContainer<?> mailpit) {
		return new Mailpit(mailpit);
	}

	@Bean
	DynamicPropertyRegistrar mailpitProperties(@Qualifier("mailpit") GenericContainer<?> mailpit) {
		return registry -> {
			registry.add("spring.mail.host", mailpit::getHost);
			registry.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
		};
	}
}
