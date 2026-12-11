package com.eduflow.course.domain;

import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Reusable pieces of a WHERE clause for {@link Course}, combined at runtime with {@link Specification#allOf}.
 *
 * <p>
 * A Spring Data derived query ({@code findByStatusAndTopicIdAndTitleContaining}) needs one method per combination of
 * filters. A {@link Specification} builds one predicate with the JPA Criteria API; a filter the user left empty
 * becomes {@link Specification#unrestricted()} and simply disappears from the SQL. (MyBatis does the same with
 * {@code <if test="...">} inside {@code <where>}.)
 */
public final class CourseSpecifications {

	/** The escape character for LIKE patterns, so a search for {@code 100%} finds a literal percent sign. */
	private static final char ESCAPE = '\\';

	private CourseSpecifications() {
	}

	public static Specification<Course> hasStatus(CourseStatus status) {
		if (status == null) {
			return Specification.unrestricted();
		}
		return (course, query, cb) -> cb.equal(course.get("status"), status);
	}

	/** {@code topic.id} is the foreign key column itself: Hibernate compares {@code topic_id} without a join. */
	public static Specification<Course> inTopic(UUID topicId) {
		if (topicId == null) {
			return Specification.unrestricted();
		}
		return (course, query, cb) -> cb.equal(course.get("topic").get("id"), topicId);
	}

	/** Case-insensitive "contains" on the title or the instructor. Blank text means no filter. */
	public static Specification<Course> matchesText(String text) {
		if (text == null || text.isBlank()) {
			return Specification.unrestricted();
		}
		String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
		return (course, query, cb) -> cb.or(
				cb.like(cb.lower(course.get("title")), pattern, ESCAPE),
				cb.like(cb.lower(course.get("instructor")), pattern, ESCAPE));
	}

	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
