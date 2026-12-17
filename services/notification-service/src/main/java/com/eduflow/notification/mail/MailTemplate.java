package com.eduflow.notification.mail;

/**
 * Every email the service sends: a subject, and the file holding its body (in
 * {@code eduflow.notification.mail.template-location}). Both may contain {@code {0}}, {@code {1}}... replaced by the
 * arguments given to {@link MailRenderer#render}, in that order; the comment of each constant lists them.
 *
 * <p>
 * Email texts are long and span many lines, so they are plain text files, not {@code messages.properties} entries
 * (docs/rules/messages.md, section "Emails").
 */
public enum MailTemplate {

	/** {0} full name, {1} email address. */
	WELCOME("Welcome to EduFlow, {0}", "welcome.txt"),

	/** {0} full name, {1} course title. */
	ENROLLMENT_CONFIRMED("You are enrolled in {1}", "enrollment-confirmed.txt"),

	/** {0} full name, {1} course title, {2} why it was cancelled (a sentence). */
	ENROLLMENT_CANCELLED("Your enrollment in {1} was cancelled", "enrollment-cancelled.txt");

	private final String subject;
	private final String file;

	MailTemplate(String subject, String file) {
		this.subject = subject;
		this.file = file;
	}

	public String subject() {
		return subject;
	}

	public String file() {
		return file;
	}
}
