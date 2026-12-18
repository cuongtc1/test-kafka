package com.eduflow.enrollment;

import com.eduflow.common.message.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Turns a stored cancellation reason ({@code saga.error.*} key) into text for SCR04, SCR05 and the admin screens. */
@Component
public class ReasonTexts {

	private static final Logger log = LoggerFactory.getLogger(ReasonTexts.class);

	private final MessageResolver messages;

	public ReasonTexts(MessageResolver messages) {
		this.messages = messages;
	}

	/** A code this service has no text for (a new reason added elsewhere) is shown as the code, and logged. */
	public String of(String code) {
		if (code == null) {
			return null;
		}
		return EnrollmentMessageKey.byCode(code).map(messages::resolve).orElseGet(() -> {
			log.warn("No text for cancellation reason '{}'", code);
			return code;
		});
	}
}
