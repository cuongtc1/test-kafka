package com.eduflow.enrollment;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Turns on Spring Data auditing: {@code @CreatedDate} / {@code @LastModifiedDate} fields of entities listening with
 * {@code AuditingEntityListener} are filled automatically. The time comes from the shared {@link Clock} bean, so tests
 * can control it.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaAuditingConfiguration {

	/**
	 * Truncated to microseconds, the precision of PostgreSQL's {@code TIMESTAMPTZ}: the value the API answers with is
	 * then exactly the one stored, and read back later.
	 */
	@Bean
	public DateTimeProvider auditingDateTimeProvider(Clock clock) {
		return () -> Optional.of(clock.instant().truncatedTo(ChronoUnit.MICROS));
	}
}
