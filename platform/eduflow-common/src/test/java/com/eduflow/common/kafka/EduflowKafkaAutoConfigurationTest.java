package com.eduflow.common.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;

class EduflowKafkaAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner().withConfiguration(
			AutoConfigurations.of(KafkaAutoConfiguration.class, EduflowKafkaAutoConfiguration.class));

	@Test
	void registersTheErrorHandlerAndKeepsTheDefaultKafkaTemplate() {
		runner.run(context -> {
			assertThat(context).hasSingleBean(CommonErrorHandler.class);
			assertThat(context.getBean(CommonErrorHandler.class)).isInstanceOf(DefaultErrorHandler.class);
			assertThat(context).as("the DLT template must not replace Boot's one").hasSingleBean(KafkaTemplate.class);
		});
	}

	@Test
	void declaresEveryTopicAndItsDeadLetterTopic() {
		runner.run(context -> assertThat(context).hasSingleBean(KafkaAdmin.NewTopics.class));

		var topics = EduflowKafkaAutoConfiguration.newTopics(new EduflowKafkaProperties.Topics(true, 2, (short) 1));

		assertThat(topics).extracting(NewTopic::name).containsExactlyInAnyOrder("eduflow.user.events",
				"eduflow.user.events.DLT", "eduflow.course.events", "eduflow.course.events.DLT",
				"eduflow.enrollment.events", "eduflow.enrollment.events.DLT", "eduflow.payment.events",
				"eduflow.payment.events.DLT");
		assertThat(topics).extracting(NewTopic::numPartitions).containsOnly(2);
	}

	@Test
	void topicCreationCanBeTurnedOff() {
		runner.withPropertyValues("eduflow.kafka.topics.create=false")
				.run(context -> assertThat(context).doesNotHaveBean(KafkaAdmin.NewTopics.class));
	}

	@Test
	void aServiceCanProvideItsOwnErrorHandler() {
		runner.withBean("customHandler", CommonErrorHandler.class, () -> new CommonErrorHandler() {
		}).run(context -> assertThat(Stream.of(context.getBeanNamesForType(CommonErrorHandler.class)))
				.containsExactly("customHandler"));
	}
}
