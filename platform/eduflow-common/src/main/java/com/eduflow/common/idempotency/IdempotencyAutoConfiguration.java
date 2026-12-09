package com.eduflow.common.idempotency;

import java.time.Clock;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Registers the {@link ProcessedEventGuard} in every service that has a database. Runs after Spring Boot has created
 * the {@link JdbcTemplate}, so the condition below can see it.
 */
@AutoConfiguration(afterName = "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration")
@ConditionalOnClass(JdbcTemplate.class)
public class IdempotencyAutoConfiguration {

	@Bean
	@ConditionalOnBean(JdbcTemplate.class)
	@ConditionalOnMissingBean
	public ProcessedEventGuard processedEventGuard(JdbcTemplate jdbcTemplate, Clock clock) {
		return new ProcessedEventGuard(jdbcTemplate, clock);
	}
}
