package com.eduflow.enrollment;

import com.eduflow.common.message.MessageKey;

/** The message keys of enrollment-service. Their texts live in {@code messages.properties}. */
public enum EnrollmentMessageKey implements MessageKey {

	ALREADY_ENROLLED("course-detail.error.alreadyEnrolled");

	private final String code;

	EnrollmentMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}
}
