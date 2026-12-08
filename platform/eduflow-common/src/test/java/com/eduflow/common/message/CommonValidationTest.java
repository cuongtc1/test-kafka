package com.eduflow.common.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommonValidationTest {

	@Test
	void everyTemplateWrapsADeclaredValidationKey() throws IllegalAccessException {
		List<String> declaredCodes = Arrays.stream(CommonMessageKey.values())
				.filter(key -> key.type() == MessageType.VALIDATION)
				.map(MessageKey::code)
				.toList();

		for (Field field : CommonValidation.class.getDeclaredFields()) {
			if (!Modifier.isStatic(field.getModifiers())) {
				continue;
			}
			String template = (String) field.get(null);
			assertThat(template).as(field.getName()).startsWith("{").endsWith("}");
			assertThat(declaredCodes).as(field.getName()).contains(template.substring(1, template.length() - 1));
		}
	}
}
