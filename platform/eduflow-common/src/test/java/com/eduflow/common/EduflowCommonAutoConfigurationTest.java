package com.eduflow.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.error.GlobalExceptionHandler;
import com.eduflow.common.message.MessageResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

class EduflowCommonAutoConfigurationTest {

	@Test
	void isRegisteredAsAnAutoConfiguration() {
		assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
				.contains(EduflowCommonAutoConfiguration.class.getName());
	}

	@Test
	void webApplicationGetsResolverAndErrorHandler() {
		new WebApplicationContextRunner()
				.withConfiguration(AutoConfigurations.of(EduflowCommonAutoConfiguration.class))
				.run(context -> {
					assertThat(context).hasSingleBean(MessageResolver.class);
					assertThat(context).hasSingleBean(GlobalExceptionHandler.class);
				});
	}

	@Test
	void nonWebApplicationGetsResolverOnly() {
		new ApplicationContextRunner()
				.withConfiguration(AutoConfigurations.of(EduflowCommonAutoConfiguration.class))
				.run(context -> {
					assertThat(context).hasSingleBean(MessageResolver.class);
					assertThat(context).doesNotHaveBean(GlobalExceptionHandler.class);
				});
	}
}
