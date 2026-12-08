package com.eduflow.common.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Base class for the {@code MessageKeysConsistencyTest} every service must have (docs/rules/messages.md, section 5).
 *
 * <p>
 * A service adds the {@code eduflow-common} test-jar as a test dependency and extends this class:
 *
 * <pre>
 * class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {
 * 	protected String propertiesResource() { return "messages.properties"; }
 * 	protected List&lt;Class&lt;? extends MessageKey&gt;&gt; keyEnums() { return List.of(CourseMessageKey.class); }
 * 	protected List&lt;String&gt; areasInOrder() { return List.of("catalog", "course-detail", "course-admin", "saga"); }
 * }
 * </pre>
 */
public abstract class AbstractMessageKeysConsistencyTest {

	/** Classpath resource holding the texts, e.g. {@code messages.properties}. */
	protected abstract String propertiesResource();

	/** Every enum declaring keys whose texts live in {@link #propertiesResource()}. */
	protected abstract List<Class<? extends MessageKey>> keyEnums();

	/** Areas allowed in the file, in the order they must appear (screen order from docs/screens.md). */
	protected abstract List<String> areasInOrder();

	@Test
	void messagesFollowTheRules() {
		List<String> violations = MessageCatalogChecker.check(propertiesResource(), keyEnums(), areasInOrder());

		assertThat(violations).as("Message rule violations in %s (see docs/rules/messages.md)", propertiesResource())
				.isEmpty();
	}
}
