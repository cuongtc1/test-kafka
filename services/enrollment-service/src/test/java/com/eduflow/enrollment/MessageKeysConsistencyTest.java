package com.eduflow.enrollment;

import com.eduflow.common.message.AbstractMessageKeysConsistencyTest;
import com.eduflow.common.message.MessageKey;
import java.util.List;

/** Applies the message rules (docs/rules/messages.md) to enrollment-service's own file. */
class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(EnrollmentMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		// The screens enrollment-service serves (docs/screens.md), then the saga
		return List.of("course-detail", "my-enrollments", "dashboard", "enrollment-admin", "saga");
	}
}
