package com.eduflow.notification.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.io.DefaultResourceLoader;

class MailRendererTest {

	private final MailRenderer renderer = renderer("classpath:mail/");

	@Test
	void placeholdersAreReplacedAsPlainText() {
		assertThat(MailRenderer.fill("Hello {0}, {1} costs {2}. Bye {0}.", "An", "Kafka 'n' Co", 1500000))
				.isEqualTo("Hello An, Kafka 'n' Co costs 1500000. Bye An.");
		assertThat(MailRenderer.fill("Price: $1 {0}", "\\o/")).as("no regex replacement syntax")
				.isEqualTo("Price: $1 \\o/");
	}

	@Test
	void aPlaceholderWithoutArgumentStopsTheEmail() {
		assertThatThrownBy(() -> MailRenderer.fill("Hello {0}, about {1}", "An"))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("{1}");
	}

	@Test
	void theCancellationEmailExplainsWhy() {
		MailRenderer.RenderedMail mail = renderer.render(MailTemplate.ENROLLMENT_CANCELLED, "Chi Le",
				"Apache Kafka for Developers", "All seats of this course are taken.");

		assertThat(mail.subject()).isEqualTo("Your enrollment in Apache Kafka for Developers was cancelled");
		assertThat(mail.body()).startsWith("Hello Chi Le,\n\nWe could not complete your enrollment in Apache Kafka")
				.contains("Reason: All seats of this course are taken.\n").doesNotContain("\r");
	}

	/** Each template file exists, and the documented arguments fill every placeholder of its subject and body. */
	@ParameterizedTest
	@EnumSource(MailTemplate.class)
	void everyTemplateRendersWithItsArguments(MailTemplate template) {
		MailRenderer.RenderedMail mail = renderer.render(template, "A", "B", "C");

		assertThat(mail.subject()).doesNotContain("{");
		assertThat(mail.body()).isNotBlank().doesNotContain("{");
	}

	@Test
	void templatesCanLiveInAFolderOutsideTheJar(@TempDir Path folder) throws Exception {
		Files.writeString(folder.resolve("welcome.txt"), "Hi {0}\r\nedited without a rebuild");

		var mail = renderer(folder.toUri().toString()).render(MailTemplate.WELCOME, "An", "an@example.com");

		assertThat(mail.body()).isEqualTo("Hi An\nedited without a rebuild");
		assertThatThrownBy(() -> renderer(folder.toUri().toString()).render(MailTemplate.ENROLLMENT_CONFIRMED, "An",
				"Kafka")).isInstanceOf(UncheckedIOException.class).hasMessageContaining("enrollment-confirmed.txt");
	}

	private static MailRenderer renderer(String location) {
		return new MailRenderer(new DefaultResourceLoader(), new MailProperties("EduFlow <no-reply@eduflow.local>",
				location));
	}
}
