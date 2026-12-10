package com.eduflow.course.domain;

/**
 * Where a course is in its life. Stored as text ({@code @Enumerated(EnumType.STRING)}), so constants may be reordered
 * or added freely; renaming one needs a migration of the stored values.
 */
public enum CourseStatus {

	/** Being prepared by an admin; never shown to students yet. */
	DRAFT,

	/** In the catalog: students can enroll. */
	PUBLISHED,

	/** Was published, now hidden again. Existing enrollments stay; new ones are refused. */
	UNPUBLISHED
}
