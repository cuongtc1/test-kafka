package com.eduflow.course;

/**
 * Bean Validation message templates for the {@code *.validation.*} keys of {@link CourseMessageKey}. Annotation
 * attributes need compile-time constants, so the enum cannot be used there directly.
 */
public final class CourseValidation {

	public static final String NEGATIVE_PRICE = "{course-admin.validation.negativePrice}";
	public static final String TOO_FEW_SEATS = "{course-admin.validation.tooFewSeats}";
	public static final String WHOLE_AMOUNT = "{course-admin.validation.wholeAmount}";

	private CourseValidation() {
	}
}
