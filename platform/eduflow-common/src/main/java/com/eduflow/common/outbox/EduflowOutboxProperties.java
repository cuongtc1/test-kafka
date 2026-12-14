package com.eduflow.common.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Outbox relay settings, all optional:
 *
 * <pre>
 * eduflow.outbox:
 *   relay-enabled: true     # false: rows are still written, but nothing sends them (some tests)
 *   poll-interval: 500ms    # pause between two looks at the table when it is empty
 *   batch-size: 100         # rows sent per transaction
 *   send-timeout: 10s       # wait at most this long for Kafka to acknowledge one message
 *   retention: 7d           # published rows are kept this long (to look at in psql), then deleted
 *   cleanup-interval: 1h
 * </pre>
 */
@ConfigurationProperties("eduflow.outbox")
public record EduflowOutboxProperties(@DefaultValue("true") boolean relayEnabled,
		@DefaultValue("500ms") Duration pollInterval, @DefaultValue("100") int batchSize,
		@DefaultValue("10s") Duration sendTimeout, @DefaultValue("7d") Duration retention,
		@DefaultValue("1h") Duration cleanupInterval) {
}
