package com.eduflow.enrollment.domain;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Pieces of the WHERE clause of the enrollment table (SCR09), combined with {@link Specification#allOf}. A filter left
 * empty becomes {@link Specification#unrestricted()} and disappears from the SQL.
 */
public final class EnrollmentSpecifications {

	private static final char ESCAPE = '\\';

	private EnrollmentSpecifications() {
	}

	public static Specification<Enrollment> hasStatus(EnrollmentStatus status) {
		if (status == null) {
			return Specification.unrestricted();
		}
		return (enrollment, query, cb) -> cb.equal(enrollment.get("status"), status);
	}

	public static Specification<Enrollment> inCourse(UUID courseId) {
		if (courseId == null) {
			return Specification.unrestricted();
		}
		return (enrollment, query, cb) -> cb.equal(enrollment.get("courseId"), courseId);
	}

	/**
	 * Case-insensitive "contains" on the student's name or email, from the local copy {@link StudentInfo}. There is no
	 * relationship between the two entities, so this is a subquery:
	 * {@code student_id IN (SELECT student_id FROM student_info WHERE ...)}. A join would work too, but the subquery
	 * never multiplies rows, so the count query used for paging stays right.
	 */
	public static Specification<Enrollment> studentMatches(String text) {
		if (text == null || text.isBlank()) {
			return Specification.unrestricted();
		}
		String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
		return (enrollment, query, cb) -> {
			Subquery<UUID> students = query.subquery(UUID.class);
			Root<StudentInfo> student = students.from(StudentInfo.class);
			students.select(student.get("studentId")).where(cb.or(
					cb.like(cb.lower(student.get("fullName")), pattern, ESCAPE),
					cb.like(cb.lower(student.get("email")), pattern, ESCAPE)));
			return enrollment.get("studentId").in(students);
		};
	}

	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
