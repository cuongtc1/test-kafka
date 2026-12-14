package com.eduflow.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.transaction.PlatformTransactionManager;

class OutboxAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(OutboxAutoConfiguration.class))
			.withBean(Clock.class, Clock::systemUTC);

	private ApplicationContextRunner withDatabaseAndKafka() {
		var dataSource = new SimpleDriverDataSource();
		return runner.withBean(JdbcTemplate.class, () -> new JdbcTemplate(dataSource))
				.withBean(PlatformTransactionManager.class, () -> new DataSourceTransactionManager(dataSource))
				.withBean(ProducerFactory.class, () -> new DefaultKafkaProducerFactory<>(Map.of()));
	}

	@Test
	void registersTheWriterAndTheRelayWhenTheServiceHasADatabaseAndKafka() {
		withDatabaseAndKafka().run(context -> {
			assertThat(context).hasSingleBean(OutboxWriter.class).hasSingleBean(OutboxRelay.class);
			assertThat(context.getBean(OutboxRelay.class).isRunning()).as("started with the context").isTrue();
		});
	}

	@Test
	void theRelayCanBeTurnedOff() {
		withDatabaseAndKafka().withPropertyValues("eduflow.outbox.relay-enabled=false")
				.run(context -> assertThat(context).hasSingleBean(OutboxWriter.class)
						.doesNotHaveBean(OutboxRelay.class));
	}

	@Test
	void staysAwayWithoutADatabase() {
		runner.run(context -> assertThat(context).doesNotHaveBean(OutboxWriter.class)
				.doesNotHaveBean(OutboxRelay.class));
	}
}
