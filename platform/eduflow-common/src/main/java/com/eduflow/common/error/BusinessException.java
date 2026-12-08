package com.eduflow.common.error;

import com.eduflow.common.message.MessageKey;

/**
 * A failure the user should be told about. It carries a {@link MessageKey}, never a text (AGENTS.md Rule 2): there is
 * deliberately no constructor taking a {@code String} message.
 *
 * <pre>
 * throw BusinessException.notFound(CourseMessageKey.COURSE_NOT_FOUND, courseId);
 * </pre>
 */
public class BusinessException extends RuntimeException {

	private final ErrorType type;
	private final transient MessageKey messageKey;
	private final transient Object[] args;

	public BusinessException(ErrorType type, MessageKey messageKey, Object... args) {
		// The exception message is for logs only: it is the key, not the translated text.
		super(messageKey.code());
		this.type = type;
		this.messageKey = messageKey;
		this.args = args.clone();
	}

	public static BusinessException badRequest(MessageKey messageKey, Object... args) {
		return new BusinessException(ErrorType.BAD_REQUEST, messageKey, args);
	}

	public static BusinessException notFound(MessageKey messageKey, Object... args) {
		return new BusinessException(ErrorType.NOT_FOUND, messageKey, args);
	}

	public static BusinessException conflict(MessageKey messageKey, Object... args) {
		return new BusinessException(ErrorType.CONFLICT, messageKey, args);
	}

	public static BusinessException businessRule(MessageKey messageKey, Object... args) {
		return new BusinessException(ErrorType.BUSINESS_RULE, messageKey, args);
	}

	public ErrorType getType() {
		return type;
	}

	public MessageKey getMessageKey() {
		return messageKey;
	}

	/** Arguments for the {0}, {1}... placeholders of the message text. */
	public Object[] getArgs() {
		return args.clone();
	}
}
