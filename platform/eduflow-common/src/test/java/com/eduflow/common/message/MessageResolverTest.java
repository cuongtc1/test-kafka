package com.eduflow.common.message;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

class MessageResolverTest {

	private final MessageResolver resolver = new MessageResolver(commonMessageSource());

	@Test
	void resolvesTextOfAKey() {
		assertThat(resolver.resolve(CommonMessageKey.NOT_FOUND)).isEqualTo("The requested data was not found.");
	}

	@Test
	void returnsTheKeyItselfWhenTheTextIsMissing() {
		MessageKey missing = () -> "common.error.doesNotExist";

		assertThat(resolver.resolve(missing)).isEqualTo("common.error.doesNotExist");
	}

	static ResourceBundleMessageSource commonMessageSource() {
		ResourceBundleMessageSource source = new ResourceBundleMessageSource();
		source.setBasenames("messages-common");
		source.setDefaultEncoding("UTF-8");
		source.setFallbackToSystemLocale(false);
		return source;
	}
}
