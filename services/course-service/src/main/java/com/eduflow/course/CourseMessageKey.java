package com.eduflow.course;

import com.eduflow.common.message.MessageKey;

/** The message keys of course-service. Their texts live in {@code messages.properties}. */
public enum CourseMessageKey implements MessageKey {

	ADMIN_ALREADY_PUBLISHED("course-admin.error.alreadyPublished"),
	ADMIN_CHANGED_MEANWHILE("course-admin.error.changedMeanwhile"),
	ADMIN_ENDS_BEFORE_STARTS("course-admin.error.endsBeforeStarts"),
	ADMIN_NOT_PUBLISHED("course-admin.error.notPublished"),
	ADMIN_SEATS_BELOW_RESERVED("course-admin.error.seatsBelowReserved"),
	ADMIN_TOPIC_NOT_FOUND("course-admin.error.topicNotFound"),

	ADMIN_NEGATIVE_PRICE("course-admin.validation.negativePrice"),
	ADMIN_TOO_FEW_SEATS("course-admin.validation.tooFewSeats"),
	ADMIN_WHOLE_AMOUNT("course-admin.validation.wholeAmount"),

	/** Reason codes of {@code SeatRejected}: carried by the event, shown later by enrollment-service. */
	SAGA_COURSE_UNAVAILABLE("saga.error.courseUnavailable"),
	SAGA_SEAT_UNAVAILABLE("saga.error.seatUnavailable");

	private final String code;

	CourseMessageKey(String code) {
		this.code = code;
	}

	@Override
	public String code() {
		return code;
	}
}
