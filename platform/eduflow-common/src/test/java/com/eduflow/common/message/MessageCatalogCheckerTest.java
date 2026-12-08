package com.eduflow.common.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Proves the checker really catches each kind of mistake, using a deliberately broken file. */
class MessageCatalogCheckerTest {

	private enum BrokenKeys implements MessageKey {

		WRONG_PASSWORD("login.error.wrongPassword"),
		BAD_CREDENTIALS("login.error.badCredentials"),
		WELCOME("login.info.welcome"),
		DONE("login.success.done"),
		TOO_SHORT("register.validation.tooShort"),
		CREATED_WITHOUT_TEXT("register.success.created");

		private final String code;

		BrokenKeys(String code) {
			this.code = code;
		}

		@Override
		public String code() {
			return code;
		}
	}

	private final List<String> violations = MessageCatalogChecker.check("checker/broken-messages.properties",
			List.of(BrokenKeys.class), List.of("login", "register"));

	@Test
	void reportsDuplicateKeys() {
		assertReported("Duplicate key 'login.error.wrongPassword'");
	}

	@Test
	void reportsMalformedKeys() {
		assertReported("Key 'badkey' does not match <area>.<type>.<name>");
	}

	@Test
	void reportsAreasNotAllowedInTheFile() {
		assertReported("Key 'catalog.error.notFound' uses area 'catalog'");
	}

	@Test
	void reportsDeclaredKeysWithoutText() {
		assertReported("Key 'register.success.created' is declared in code but has no text");
	}

	@Test
	void reportsOrphanTexts() {
		assertReported("Key 'catalog.error.notFound' (line 8) is not declared in any MessageKey enum");
	}

	@Test
	void reportsSingleQuotes() {
		assertReported("Text of 'login.error.badCredentials' (line 3) contains a single quote");
	}

	@Test
	void reportsWrongPlaceholderStyle() {
		assertReported("Text of 'login.info.welcome' (line 5) has placeholder {name}; use indexes like {0}");
		assertReported("Text of 'register.validation.tooShort' (line 6) has placeholder {0}; use annotation attribute names");
	}

	@Test
	void reportsKeysOutOfOrder() {
		assertReported("Key 'login.error.badCredentials' (line 3) must come before 'login.error.wrongPassword'");
		assertReported("Key 'login.success.done' (line 7): area 'login' must come before area 'register'");
	}

	@Test
	void reportsAMissingFile() {
		assertThat(MessageCatalogChecker.check("checker/nope.properties", List.of(), List.of()))
				.contains("Resource 'checker/nope.properties' not found on the classpath");
	}

	private void assertReported(String expectedStart) {
		assertThat(violations).as("violations").anySatisfy(violation -> assertThat(violation).startsWith(expectedStart));
	}
}
