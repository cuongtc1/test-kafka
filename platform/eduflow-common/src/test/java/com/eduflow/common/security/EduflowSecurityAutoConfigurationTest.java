package com.eduflow.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

class EduflowSecurityAutoConfigurationTest {

	private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(EduflowSecurityAutoConfiguration.class));

	@Test
	void refusesToStartWithoutASecret() {
		runner.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("eduflow.security.jwt.secret"));
	}

	@Test
	void refusesASecretTooShortForHs256() {
		runner.withPropertyValues("eduflow.security.jwt.secret=too-short")
				.run(context -> assertThat(context).hasFailed()
						.getFailure()
						.rootCause()
						.hasMessageContaining("eduflow.security.jwt.secret"));
	}
}
