package com.eduflow.common.message;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks a messages properties file against the message keys declared in code (docs/rules/messages.md).
 * Returns every violation found, so one test run reports all problems at once.
 */
public final class MessageCatalogChecker {

	private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^}]*)}");
	private static final Pattern NAMED_PLACEHOLDER = Pattern.compile("[a-z][a-zA-Z]*");
	private static final Pattern INDEXED_PLACEHOLDER = Pattern.compile("\\d+(,.*)?");

	private MessageCatalogChecker() {
	}

	/**
	 * @param propertiesResource classpath resource, e.g. {@code messages.properties}
	 * @param keyEnums enums implementing {@link MessageKey} whose texts live in that file
	 * @param areasInOrder the areas allowed in that file, in the order they must appear
	 */
	public static List<String> check(String propertiesResource, List<Class<? extends MessageKey>> keyEnums,
			List<String> areasInOrder) {
		List<String> violations = new ArrayList<>();
		List<Entry> entries = readEntries(propertiesResource, violations);
		List<String> declaredCodes = declaredCodes(keyEnums, violations);

		Map<String, Entry> byKey = new LinkedHashMap<>();
		for (Entry entry : entries) {
			if (byKey.putIfAbsent(entry.key(), entry) != null) {
				violations.add("Duplicate key '%s' (line %d)".formatted(entry.key(), entry.line()));
			}
		}

		Set<String> allCodes = new HashSet<>(byKey.keySet());
		allCodes.addAll(declaredCodes);
		for (String code : allCodes.stream().sorted().toList()) {
			Matcher matcher = MessageKey.FORMAT.matcher(code);
			if (!matcher.matches()) {
				violations.add("Key '%s' does not match <area>.<type>.<name>".formatted(code));
			}
			else if (!areasInOrder.contains(matcher.group("area"))) {
				violations.add("Key '%s' uses area '%s', allowed here: %s".formatted(code, matcher.group("area"),
						areasInOrder));
			}
		}

		for (String code : declaredCodes) {
			if (!byKey.containsKey(code)) {
				violations.add("Key '%s' is declared in code but has no text in %s".formatted(code, propertiesResource));
			}
		}
		for (Entry entry : byKey.values()) {
			if (!declaredCodes.contains(entry.key())) {
				violations.add("Key '%s' (line %d) is not declared in any MessageKey enum (orphan)".formatted(entry.key(),
						entry.line()));
			}
			checkText(entry, violations);
		}

		checkOrder(entries, areasInOrder, violations);
		return violations;
	}

	private static void checkText(Entry entry, List<String> violations) {
		String where = "'%s' (line %d)".formatted(entry.key(), entry.line());
		if (entry.value().isBlank()) {
			violations.add("Text of %s is empty".formatted(where));
		}
		if (entry.value().contains("'")) {
			violations.add("Text of %s contains a single quote; rephrase without it".formatted(where));
		}
		boolean validation = entry.key().contains("." + MessageType.VALIDATION.id() + ".");
		Matcher placeholders = PLACEHOLDER.matcher(entry.value());
		while (placeholders.find()) {
			String inside = placeholders.group(1);
			boolean ok = validation ? NAMED_PLACEHOLDER.matcher(inside).matches()
					: INDEXED_PLACEHOLDER.matcher(inside).matches();
			if (!ok) {
				violations.add("Text of %s has placeholder {%s}; use %s".formatted(where, inside,
						validation ? "annotation attribute names like {max}" : "indexes like {0}"));
			}
		}
		if (!validation) {
			try {
				new MessageFormat(entry.value());
			}
			catch (IllegalArgumentException ex) {
				violations.add("Text of %s is not a valid MessageFormat pattern: %s".formatted(where, ex.getMessage()));
			}
		}
	}

	/** Areas must appear in the declared order as contiguous blocks; inside an area keys are sorted by type, then name. */
	private static void checkOrder(List<Entry> entries, List<String> areasInOrder, List<String> violations) {
		Comparator<String> byTypeThenName = Comparator.comparing((String key) -> key.split("\\.")[1])
				.thenComparing(key -> key.split("\\.")[2]);
		Entry previous = null;
		for (Entry entry : entries) {
			if (previous != null && MessageKey.FORMAT.matcher(entry.key()).matches()
					&& MessageKey.FORMAT.matcher(previous.key()).matches()) {
				int previousArea = areasInOrder.indexOf(area(previous.key()));
				int currentArea = areasInOrder.indexOf(area(entry.key()));
				if (currentArea < previousArea) {
					violations.add("Key '%s' (line %d): area '%s' must come before area '%s'".formatted(entry.key(),
							entry.line(), area(entry.key()), area(previous.key())));
				}
				else if (currentArea == previousArea && byTypeThenName.compare(previous.key(), entry.key()) > 0) {
					violations.add("Key '%s' (line %d) must come before '%s' (sort by type, then name)"
							.formatted(entry.key(), entry.line(), previous.key()));
				}
			}
			previous = entry;
		}
	}

	private static String area(String key) {
		return key.substring(0, key.indexOf('.'));
	}

	private static List<String> declaredCodes(List<Class<? extends MessageKey>> keyEnums, List<String> violations) {
		List<String> codes = new ArrayList<>();
		for (Class<? extends MessageKey> keyEnum : keyEnums) {
			MessageKey[] constants = keyEnum.getEnumConstants();
			if (constants == null) {
				violations.add("%s must be an enum".formatted(keyEnum.getName()));
				continue;
			}
			for (MessageKey key : constants) {
				if (codes.contains(key.code())) {
					violations.add("Key '%s' is declared twice (%s)".formatted(key.code(), keyEnum.getSimpleName()));
				}
				codes.add(key.code());
			}
		}
		return codes;
	}

	private static List<Entry> readEntries(String resource, List<String> violations) {
		InputStream stream = MessageCatalogChecker.class.getClassLoader().getResourceAsStream(resource);
		if (stream == null) {
			violations.add("Resource '%s' not found on the classpath".formatted(resource));
			return List.of();
		}
		List<Entry> entries = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
			String line;
			int number = 0;
			while ((line = reader.readLine()) != null) {
				number++;
				String trimmed = line.strip();
				if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
					continue;
				}
				int separator = trimmed.indexOf('=');
				if (separator < 0 || trimmed.endsWith("\\")) {
					violations.add("Line %d: expected one 'key=text' per line: %s".formatted(number, trimmed));
					continue;
				}
				entries.add(new Entry(trimmed.substring(0, separator).strip(), trimmed.substring(separator + 1).strip(),
						number));
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return entries;
	}

	private record Entry(String key, String value, int line) {
	}
}
