package com.eduflow.course.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.course.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

/** How {@link Course} and {@link Topic} map to the tables, checked against a real PostgreSQL. */
@IntegrationTest
class CourseMappingTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");
	private static final UUID JAVA_FUNDAMENTALS = UUID.fromString("00000000-0000-7000-8000-000000000201");

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TopicRepository topics;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void theSeedHasFourTopicsAndCoursesInEveryStatus() {
		assertThat(topics.findAll()).extracting(Topic::getName)
				.contains("Programming", "Data", "Design", "Business");

		// Other test classes may add courses to the same database: keep only the seed rows
		Map<CourseStatus, Long> seedByStatus = courses.findAll().stream()
				.filter(course -> course.getId().toString().startsWith("00000000-0000-7000-8000-000000000"))
				.collect(Collectors.groupingBy(Course::getStatus, Collectors.counting()));
		assertThat(seedByStatus).containsExactlyInAnyOrderEntriesOf(
				Map.of(CourseStatus.PUBLISHED, 6L, CourseStatus.DRAFT, 1L, CourseStatus.UNPUBLISHED, 1L));
	}

	@Test
	void theTopicOfACourseIsLoadedOnlyWhenUsed() {
		transaction.executeWithoutResult(status -> {
			Course course = courses.findById(JAVA_FUNDAMENTALS).orElseThrow();

			// A placeholder (proxy) that only knows the id taken from the topic_id column
			assertThat(Hibernate.isInitialized(course.getTopic())).isFalse();
			assertThat(course.getTopic().getId()).isEqualTo(PROGRAMMING);

			// The first real getter fires "select ... from topic where id = ?"
			assertThat(course.getTopic().getName()).isEqualTo("Programming");
			assertThat(Hibernate.isInitialized(course.getTopic())).isTrue();
		});
	}

	@Test
	void aNewCourseIsADraftWithAuditTimestamps() {
		Course saved = courses.saveAndFlush(new Course(topics.getReferenceById(PROGRAMMING), " Clean Code ",
				"Readable, testable code.", "Minh Pham", new BigDecimal("1000000"), 12, LocalDate.of(2027, 5, 3),
				LocalDate.of(2027, 6, 14)));

		assertThat(saved.getStatus()).isEqualTo(CourseStatus.DRAFT);
		assertThat(saved.getSeatsLeft()).isEqualTo(12);
		assertThat(saved.getCreatedAt()).isNotNull().isEqualTo(saved.getUpdatedAt());
		// @Enumerated(STRING): the column holds the name, not the position
		assertThat(jdbc.queryForObject("SELECT status FROM course WHERE id = ?", String.class, saved.getId()))
				.isEqualTo("DRAFT");
	}

	@Test
	void anUpdateMovesUpdatedAtButNotCreatedAt() {
		Course saved = courses.saveAndFlush(new Course(topics.getReferenceById(PROGRAMMING), "Refactoring",
				"Improve code step by step.", "Lan Hoang", new BigDecimal("1200000"), 10, LocalDate.of(2027, 5, 3),
				LocalDate.of(2027, 6, 14)));
		// Read back: PostgreSQL keeps microseconds, the Java Instant had nanoseconds
		Course stored = courses.findById(saved.getId()).orElseThrow();

		Course updated = transaction.execute(status -> {
			Course course = courses.findById(saved.getId()).orElseThrow();
			ReflectionTestUtils.setField(course, "title", "Refactoring, 2nd edition"); // no setter before step 3.2
			return course;
		});

		// The UPDATE was sent at commit without any save() call: dirty checking, explained in step 3.2
		assertThat(updated.getCreatedAt()).isEqualTo(stored.getCreatedAt());
		assertThat(updated.getUpdatedAt()).isAfter(stored.getUpdatedAt());
	}
}
