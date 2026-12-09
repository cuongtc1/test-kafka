package com.eduflow.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

class IdempotencyAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(IdempotencyAutoConfiguration.class))
			.withBean(Clock.class, Clock::systemUTC);

	@Test
	void registersTheGuardWhenTheServiceHasADatabase() {
		runner.withBean(JdbcTemplate.class, () -> new JdbcTemplate(new SimpleDriverDataSource()))
				.run(context -> assertThat(context).hasSingleBean(ProcessedEventGuard.class));
	}

	@Test
	void staysAwayWithoutADatabase() {
		runner.run(context -> assertThat(context).doesNotHaveBean(ProcessedEventGuard.class));
	}
}
