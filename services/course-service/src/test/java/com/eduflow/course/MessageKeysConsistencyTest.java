package com.eduflow.course;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.message.AbstractMessageKeysConsistencyTest;
import com.eduflow.common.message.MessageKey;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Applies the message rules (docs/rules/messages.md) to course-service's own file. */
class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(CourseMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		// The screens course-service serves (docs/screens.md), then the saga
		return List.of("catalog", "course-detail", "course-admin", "saga");
	}

	@Test
	void validationTemplatesWrapDeclaredKeys() {
		assertThat(List.of(CourseValidation.NEGATIVE_PRICE, CourseValidation.TOO_FEW_SEATS,
				CourseValidation.WHOLE_AMOUNT)).containsExactly(
						"{" + CourseMessageKey.ADMIN_NEGATIVE_PRICE.code() + "}",
						"{" + CourseMessageKey.ADMIN_TOO_FEW_SEATS.code() + "}",
						"{" + CourseMessageKey.ADMIN_WHOLE_AMOUNT.code() + "}");
	}
}
