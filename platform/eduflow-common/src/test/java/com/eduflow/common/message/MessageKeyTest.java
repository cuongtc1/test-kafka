package com.eduflow.common.message;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MessageKeyTest {

	@Test
	void splitsCodeIntoAreaAndType() {
		MessageKey key = () -> "course-admin.success.created";

		assertThat(key.area()).isEqualTo("course-admin");
		assertThat(key.type()).isEqualTo(MessageType.SUCCESS);
	}

	@Test
	void formatAcceptsWellFormedKeys() {
		assertThat(MessageKey.FORMAT.matcher("common.error.notFound").matches()).isTrue();
		assertThat(MessageKey.FORMAT.matcher("my-enrollments.info.empty").matches()).isTrue();
	}

	@Test
	void formatRejectsMalformedKeys() {
		assertThat(MessageKey.FORMAT.matcher("common.notFound").matches()).as("missing type").isFalse();
		assertThat(MessageKey.FORMAT.matcher("common.oops.notFound").matches()).as("unknown type").isFalse();
		assertThat(MessageKey.FORMAT.matcher("Common.error.notFound").matches()).as("upper-case area").isFalse();
		assertThat(MessageKey.FORMAT.matcher("course_admin.error.x").matches()).as("underscore in area").isFalse();
		assertThat(MessageKey.FORMAT.matcher("common.error.NotFound").matches()).as("name not camelCase").isFalse();
	}
}
