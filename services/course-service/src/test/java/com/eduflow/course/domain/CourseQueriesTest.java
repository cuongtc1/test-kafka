package com.eduflow.course.domain;

import static com.eduflow.course.domain.CourseSpecifications.hasStatus;
import static com.eduflow.course.domain.CourseSpecifications.inTopic;
import static com.eduflow.course.domain.CourseSpecifications.matchesText;
import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.course.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.UUID;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * How many SQL statements a read costs, counted by Hibernate's statistics. The same numbers show up in the SQL log
 * ({@code org.hibernate.SQL: debug}) when the tests run.
 */
@IntegrationTest
class CourseQueriesTest {

	private static final UUID PROGRAMMING = UUID.fromString("00000000-0000-7000-8000-000000000101");
	private static final UUID KAFKA_COURSE = UUID.fromString("00000000-0000-7000-8000-000000000203");
	private static final UUID DRAFT_COURSE = UUID.fromString("00000000-0000-7000-8000-000000000207");

	@Autowired
	private CourseRepository courses;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@PersistenceContext
	private EntityManager entityManager;

	private Statistics statistics;

	@BeforeEach
	void setUp() {
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
	}

	@Test
	void lazyTopicsCostOneMoreSelectPerTopic() {
		transaction.executeWithoutResult(status -> {
			statistics.clear();
			List<Course> all = courses.findAll(); // 1: SELECT ... FROM course

			// A LAZY proxy already knows its id (it is the foreign key column): no SELECT for that
			long distinctTopics = all.stream().map(course -> course.getTopic().getId()).distinct().count();
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);

			all.forEach(course -> course.getTopic().getName()); // + one SELECT ... FROM topic per distinct topic
			// "N+1": here N is the number of distinct topics, because the persistence context keeps each loaded topic
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(1 + distinctTopics);
		});
	}

	@Test
	void theEntityGraphFetchesTheTopicInTheSameSelect() {
		transaction.executeWithoutResult(status -> {
			statistics.clear();
			Page<Course> page = courses.findAll(hasStatus(CourseStatus.PUBLISHED),
					PageRequest.of(0, 3, Sort.by("startsOn", "title")));

			// SELECT ... FROM course LEFT JOIN topic ... LIMIT 3, then SELECT COUNT(*) for the page total
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
			assertThat(page.getContent()).hasSize(3).allMatch(course -> Hibernate.isInitialized(course.getTopic()));

			page.forEach(course -> course.getTopic().getName());
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
		});
	}

	@Test
	void joinFetchLoadsOneCourseWithItsTopic() {
		transaction.executeWithoutResult(status -> {
			statistics.clear();
			Course course = courses.findWithTopic(KAFKA_COURSE, CourseStatus.PUBLISHED).orElseThrow();

			assertThat(course.getTopic().getName()).isEqualTo("Programming");
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
		});
		assertThat(courses.findWithTopic(DRAFT_COURSE, CourseStatus.PUBLISHED)).isEmpty();
	}

	@Test
	void aDtoProjectionSelectsOnlyColumnsAndManagesNothing() {
		transaction.executeWithoutResult(status -> {
			statistics.clear();
			List<CourseCard> cards = entityManager.createQuery("""
					select c.title, t.name from Course c join c.topic t
					where c.status = :status order by c.title""", CourseCard.class)
					.setParameter("status", CourseStatus.PUBLISHED)
					.getResultList();

			assertThat(cards).contains(new CourseCard("Apache Kafka for Developers", "Programming"));
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
			// Plain records, not entities: nothing in the persistence context, no snapshot, no dirty checking
			assertThat(entityManager.unwrap(Session.class).getStatistics().getEntityCount()).isZero();
		});
	}

	@Test
	void specificationsCombineOnlyTheFiltersGiven() {
		Specification<Course> programmingCoursesAboutKafka = Specification.allOf(hasStatus(CourseStatus.PUBLISHED),
				inTopic(PROGRAMMING), matchesText("  KAFKA "));
		assertThat(courses.findAll(programmingCoursesAboutKafka)).extracting(Course::getTitle)
				.contains("Apache Kafka for Developers")
				.allMatch(title -> title.toLowerCase().contains("kafka"));

		assertThat(courses.findAll(Specification.allOf(hasStatus(null), inTopic(null), matchesText(" "))))
				.hasSameSizeAs(courses.findAll());
		// "%" is escaped: it matches a literal percent sign, not every title
		assertThat(courses.findAll(matchesText("%"))).isEmpty();
	}

	/** The columns a catalog card needs, and nothing else. */
	record CourseCard(String title, String topicName) {
	}
}
