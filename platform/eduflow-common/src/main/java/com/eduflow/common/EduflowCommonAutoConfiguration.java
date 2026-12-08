package com.eduflow.common;

import com.eduflow.common.error.GlobalExceptionHandler;
import com.eduflow.common.message.MessageResolver;
import java.time.Clock;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;

/**
 * Registers the shared beans in every service that depends on {@code eduflow-common}, without the service having to
 * scan the {@code com.eduflow.common} package. Listed in
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 *
 * <p>
 * The service must load the common messages next to its own: {@code spring.messages.basename: messages,messages-common}.
 */
@AutoConfiguration
public class EduflowCommonAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	@ConditionalOnMissingBean
	public MessageResolver messageResolver(MessageSource messageSource) {
		return new MessageResolver(messageSource);
	}

	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
	public GlobalExceptionHandler globalExceptionHandler(MessageResolver messageResolver, Clock clock) {
		return new GlobalExceptionHandler(messageResolver, clock);
	}
}
