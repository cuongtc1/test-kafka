package com.eduflow.notification.monitor;

import org.apache.kafka.clients.admin.Admin;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
class KafkaAdminConfiguration {

	/**
	 * One Kafka admin client for the monitor's questions (groups, offsets), reused by every request and closed with the
	 * application. Its connection settings are Spring Boot's ({@code spring.kafka.*}).
	 */
	@Bean(destroyMethod = "close")
	Admin monitorAdmin(KafkaAdmin kafkaAdmin) {
		return Admin.create(kafkaAdmin.getConfigurationProperties());
	}
}
