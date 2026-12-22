package com.eduflow.course.catalog;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.TestTokens;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The student catalog (SCR03) and course detail (SCR04) against the seed data. */
@IntegrationTest
class CatalogApiTest {

	private static final String DESIGN = "00000000-0000-7000-8000-000000000103";
	private static final String KAFKA_COURSE = "00000000-0000-7000-8000-000000000203";
	private static final String DRAFT_COURSE = "00000000-0000-7000-8000-000000000207";
	private static final String UNPUBLISHED_COURSE = "00000000-0000-7000-8000-000000000208";

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void theCatalogNeedsALogin() throws Exception {
		mvc.perform(get("/api/courses")).andExpect(status().isUnauthorized());
	}

	@Test
	void theFirstPageListsPublishedCoursesSoonestFirst() throws Exception {
		catalog("")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.size").value(12))
				.andExpect(jsonPath("$.page.number").value(0))
				.andExpect(jsonPath("$.page.totalElements").value(greaterThanOrEqualTo(6)))
				.andExpect(jsonPath("$.content[0].title").value("Java Fundamentals"))
				.andExpect(jsonPath("$.content[*].title").value(not(hasItem("Product Management 101"))))
				.andExpect(jsonPath("$.content[*].title").value(not(hasItem("Spreadsheet Tricks"))))
				.andExpect(jsonPath("$.content[0].description").doesNotExist());
	}

	@Test
	void pagesAreChosenByTheClientAndCapped() throws Exception {
		catalog("?page=1&size=2")
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.page.number").value(1))
				.andExpect(jsonPath("$.page.size").value(2));
		catalog("?size=1000").andExpect(jsonPath("$.page.size").value(50));
	}

	@Test
	void filtersByTextAndTopic() throws Exception {
		catalog("?q=KAFKA")
				.andExpect(jsonPath("$.content[*].title").value(hasItem("Apache Kafka for Developers")));
		catalog("?q=tuan do")
				.andExpect(jsonPath("$.content[*].instructor").value(everyItem(is("Tuan Do"))));
		catalog("?topicId=" + DESIGN)
				.andExpect(jsonPath("$.content[*].topicName").value(everyItem(is("Design"))))
				.andExpect(jsonPath("$.content[*].title").value(hasItem("UI Design Basics")));
		catalog("?q=%25").andExpect(jsonPath("$.page.totalElements").value(0)); // a literal "%"
	}

	@Test
	void badFiltersAreRejected() throws Exception {
		catalog("?q=" + "x".repeat(101))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("q"))
				.andExpect(jsonPath("$.fieldErrors[0].messageKey").value("common.validation.tooLong"));
		catalog("?topicId=not-a-uuid")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.badRequest"));
	}

	@Test
	void theDetailShowsOnlyPublishedCourses() throws Exception {
		detail(KAFKA_COURSE)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Apache Kafka for Developers"))
				.andExpect(jsonPath("$.topicName").value("Programming"))
				.andExpect(jsonPath("$.description").isNotEmpty())
				.andExpect(jsonPath("$.seatsLeft").value(3));
		detail(DRAFT_COURSE)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.messageKey").value("common.error.notFound"));
	}

	@Test
	void summariesNameTheCoursesOfEnrollmentsButNeverDrafts() throws Exception {
		mvc.perform(get("/api/courses/summaries").param("ids", KAFKA_COURSE, UNPUBLISHED_COURSE, DRAFT_COURSE,
				"00000000-0000-7000-8000-000000000999").header(HttpHeaders.AUTHORIZATION, tokens.student()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[*].title", containsInAnyOrder("Apache Kafka for Developers",
						"Spreadsheet Tricks")))
				.andExpect(jsonPath("$[*].topicName", containsInAnyOrder("Programming", "Business")))
				.andExpect(jsonPath("$[0].startsOn").isNotEmpty());
	}

	@Test
	void summariesAcceptAtMostFiftyIds() throws Exception {
		String[] ids = new String[CatalogController.MAX_IDS + 1];
		Arrays.fill(ids, KAFKA_COURSE);

		mvc.perform(get("/api/courses/summaries").param("ids", ids).header(HttpHeaders.AUTHORIZATION,
				tokens.student())).andExpect(status().isBadRequest());
	}

	private ResultActions catalog(String query) throws Exception {
		return mvc.perform(get("/api/courses" + query).header(HttpHeaders.AUTHORIZATION, tokens.student()));
	}

	private ResultActions detail(String id) throws Exception {
		return mvc.perform(get("/api/courses/{id}", id).header(HttpHeaders.AUTHORIZATION, tokens.student()));
	}
}
