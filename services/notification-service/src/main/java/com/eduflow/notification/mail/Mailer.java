package com.eduflow.notification.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Sends a plain-text email over SMTP ({@code spring.mail.*}: Mailpit in development).
 *
 * <p>
 * Sending is a side effect outside the database: it cannot be rolled back. A failure throws, so the Kafka record is
 * retried; an email sent just before a failed commit is sent again on the retry. Duplicates are possible, lost emails
 * are not (at-least-once).
 */
@Component
public class Mailer {

	private static final Logger log = LoggerFactory.getLogger(Mailer.class);

	private final JavaMailSender sender;
	private final MailRenderer renderer;
	private final MailProperties properties;

	public Mailer(JavaMailSender sender, MailRenderer renderer, MailProperties properties) {
		this.sender = sender;
		this.renderer = renderer;
		this.properties = properties;
	}

	/** @throws org.springframework.mail.MailException when the SMTP server refuses it or cannot be reached */
	public void send(String to, MailTemplate template, Object... args) {
		MailRenderer.RenderedMail mail = renderer.render(template, args);
		var message = new SimpleMailMessage();
		message.setFrom(properties.from());
		message.setTo(to);
		message.setSubject(mail.subject());
		message.setText(mail.body());
		sender.send(message);
		log.info("Sent {} to {}", template, to);
	}
}
