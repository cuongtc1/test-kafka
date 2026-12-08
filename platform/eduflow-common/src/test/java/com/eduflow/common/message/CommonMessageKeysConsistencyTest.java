package com.eduflow.common.message;

import java.util.List;

/** Applies the message rules to the common module's own file. */
class CommonMessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages-common.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(CommonMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		return List.of("common");
	}
}
