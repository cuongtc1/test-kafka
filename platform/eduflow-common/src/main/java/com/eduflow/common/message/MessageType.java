package com.eduflow.common.message;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The second segment of a message key: {@code <area>.<type>.<name>}.
 */
public enum MessageType {

	CONFIRM, ERROR, INFO, SUCCESS, VALIDATION, WARNING;

	/** The lower-case form used inside message keys, e.g. {@code error}. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Optional<MessageType> fromId(String id) {
		return Arrays.stream(values()).filter(type -> type.id().equals(id)).findFirst();
	}
}
