package com.eduflow.notification.mail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Turns a {@link MailTemplate} and its arguments into the subject and body to send.
 *
 * <p>
 * The body file is read on every email, not cached: with a {@code file:} location, an edited text is used at once.
 * Placeholders are replaced as plain text, not with {@code MessageFormat}, which would treat single quotes as escapes
 * and write numbers its own way ("1,500,000").
 */
@Component
public class MailRenderer {

	private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

	private final ResourceLoader resources;
	private final MailProperties properties;

	public MailRenderer(ResourceLoader resources, MailProperties properties) {
		this.resources = resources;
		this.properties = properties;
	}

	public RenderedMail render(MailTemplate template, Object... args) {
		return new RenderedMail(fill(template.subject(), args), fill(body(template), args));
	}

	/**
	 * Replaces {@code {0}}, {@code {1}}... with the arguments.
	 *
	 * @throws IllegalStateException
	 *             when the text uses a placeholder with no argument: better no email than "Hello {0}"
	 */
	static String fill(String text, Object... args) {
		Matcher matcher = PLACEHOLDER.matcher(text);
		StringBuilder result = new StringBuilder();
		while (matcher.find()) {
			int index = Integer.parseInt(matcher.group(1));
			if (index >= args.length) {
				throw new IllegalStateException(
						"Placeholder {" + index + "} has no argument (" + args.length + " given) in: " + text);
			}
			matcher.appendReplacement(result, Matcher.quoteReplacement(String.valueOf(args[index])));
		}
		return matcher.appendTail(result).toString();
	}

	private String body(MailTemplate template) {
		Resource file = resources.getResource(properties.templateLocation() + template.file());
		try {
			// Templates are saved with LF; a copy edited on Windows may have CRLF: send one kind of line break
			return file.getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
		}
		catch (IOException e) {
			throw new UncheckedIOException("Cannot read the mail template " + file, e);
		}
	}

	/** What to send. */
	public record RenderedMail(String subject, String body) {
	}
}
