package com.eduflow.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.message.AbstractMessageKeysConsistencyTest;
import com.eduflow.common.message.MessageKey;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Applies the message rules (docs/rules/messages.md) to user-service's own file. */
class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(UserMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		return List.of("login", "register");
	}

	@Test
	void validationTemplatesWrapDeclaredKeys() {
		assertThat(UserValidation.PASSWORD_TOO_SHORT)
				.isEqualTo("{" + UserMessageKey.REGISTER_PASSWORD_TOO_SHORT.code() + "}");
	}
}
