package com.eduflow.notification.email;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.notification.mail.MailTemplate;
import com.eduflow.notification.mail.Mailer;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The welcome email of a new student (SCR02: sign-up → UserRegistered → welcome email). */
@Service
public class AccountMailService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "notification-welcome-mail";

	private final ProcessedEventGuard guard;
	private final Mailer mailer;

	public AccountMailService(ProcessedEventGuard guard, Mailer mailer) {
		this.guard = guard;
		this.mailer = mailer;
	}

	/**
	 * The mark and the email in one transaction: if sending fails, the mark is rolled back and the retry sends again.
	 * The event itself carries the address, so this does not depend on the contact copy.
	 */
	@Transactional
	public void welcome(UUID eventId, UserRegistered user) {
		if (guard.markProcessed(eventId, CONSUMER)) {
			mailer.send(user.email(), MailTemplate.WELCOME, user.fullName(), user.email());
		}
	}
}
