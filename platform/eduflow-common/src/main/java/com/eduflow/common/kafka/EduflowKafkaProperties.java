package com.eduflow.common.kafka;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Shared Kafka settings, all optional:
 *
 * <pre>
 * eduflow.kafka:
 *   retry:
 *     max-attempts: 3      # 1 first try + 2 retries, then the Dead Letter Topic
 *     interval: 1s         # pause between two attempts
 *   topics:
 *     create: true         # create the business topics and their DLTs at startup
 *     partitions: 3
 *     replicas: 1          # 1 broker in dev
 * </pre>
 */
@ConfigurationProperties("eduflow.kafka")
public record EduflowKafkaProperties(@DefaultValue Retry retry, @DefaultValue Topics topics) {

	public record Retry(@DefaultValue("3") int maxAttempts, @DefaultValue("1s") Duration interval) {
	}

	public record Topics(@DefaultValue("true") boolean create, @DefaultValue("3") int partitions,
			@DefaultValue("1") short replicas) {
	}
}
