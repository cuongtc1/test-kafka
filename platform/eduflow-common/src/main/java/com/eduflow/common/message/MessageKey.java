package com.eduflow.common.message;

import java.util.regex.Pattern;

/**
 * A key into {@code messages.properties} for a user-facing message (AGENTS.md Rule 2).
 *
 * <p>
 * Keys are declared only as constants of an {@code enum} implementing this interface, one enum per message area group
 * (e.g. {@link CommonMessageKey}). Because enums cannot be instantiated ad hoc, every key in the code base is declared in
 * one place and can be checked by {@code AbstractMessageKeysConsistencyTest}.
 *
 * <p>
 * Format: {@code <area>.<type>.<name>}, e.g. {@code course-admin.success.created}. See {@code docs/rules/messages.md}.
 */
public interface MessageKey {

	/** {@code area}: lower-case words joined by '-'; {@code type}: a {@link MessageType}; {@code name}: camelCase. */
	Pattern FORMAT = Pattern.compile(
			"^(?<area>[a-z][a-z0-9]*(?:-[a-z0-9]+)*)\\.(?<type>confirm|error|info|success|validation|warning)\\.(?<name>[a-z][a-zA-Z0-9]*)$");

	/** The full key, e.g. {@code common.error.notFound}. */
	String code();

	/** The first segment, e.g. {@code common}. */
	default String area() {
		return code().substring(0, code().indexOf('.'));
	}

	/** The second segment as a {@link MessageType}. */
	default MessageType type() {
		String withoutArea = code().substring(code().indexOf('.') + 1);
		String typeId = withoutArea.substring(0, withoutArea.indexOf('.'));
		return MessageType.fromId(typeId).orElseThrow(() -> new IllegalStateException("Malformed message key: " + code()));
	}
}
