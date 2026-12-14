package com.eduflow.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.common.message.AbstractMessageKeysConsistencyTest;
import com.eduflow.common.message.MessageKey;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Applies the message rules (docs/rules/messages.md) to payment-service's own file. */
class MessageKeysConsistencyTest extends AbstractMessageKeysConsistencyTest {

	@Override
	protected String propertiesResource() {
		return "messages.properties";
	}

	@Override
	protected List<Class<? extends MessageKey>> keyEnums() {
		return List.of(PaymentMessageKey.class);
	}

	@Override
	protected List<String> areasInOrder() {
		// The screens payment-service serves (docs/screens.md), then the saga
		return List.of("event-monitor", "saga");
	}

	@Test
	void validationTemplatesWrapDeclaredKeys() {
		assertThat(PaymentValidation.FAILURE_RATE_RANGE)
				.isEqualTo("{" + PaymentMessageKey.FAILURE_RATE_RANGE.code() + "}");
	}
}
