package com.eduflow.notification;

import com.eduflow.common.message.AbstractMessageKeysConsistencyTest;
import com.eduflow.common.message.MessageKey;
import java.util.List;

/** Applies the message rules (docs/rules/messages.md) to notification-service's own file. */
class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(NotificationMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		// The screens notification-service serves (docs/screens.md), then the saga
		return List.of("notifications", "event-monitor", "saga");
	}
}
