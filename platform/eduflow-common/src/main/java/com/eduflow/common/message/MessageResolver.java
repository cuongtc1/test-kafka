package com.eduflow.common.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * Turns a {@link MessageKey} into the text shown to the user, in the locale of the current request.
 */
public class MessageResolver {

	private static final Logger log = LoggerFactory.getLogger(MessageResolver.class);

	private final MessageSource messageSource;

	public MessageResolver(MessageSource messageSource) {
		this.messageSource = messageSource;
	}

	/**
	 * Resolves the text of {@code key}. A missing key never breaks the response: it is logged and the key itself is
	 * returned, so the problem is visible but the user still gets an answer.
	 */
	public String resolve(MessageKey key, Object... args) {
		try {
			return messageSource.getMessage(key.code(), args, LocaleContextHolder.getLocale());
		}
		catch (NoSuchMessageException ex) {
			log.warn("Missing message for key '{}'", key.code());
			return key.code();
		}
	}
}
