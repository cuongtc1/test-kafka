package com.eduflow.course.admin;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.TestTokens;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The admin course API (SCR08) through the real security chain, against a real PostgreSQL. */
@IntegrationTest
class CourseAdminApiTest {

	private static final String PROGRAMMING = "00000000-0000-7000-8000-000000000101";
	private static final String UNKNOWN = "00000000-0000-7000-8000-999999999999";

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private JdbcTemplate jdbc;

	private MockMvc mvc;
	private TestTokens tokens;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void anAdminCreatesADraftAndReadsItBack() throws Exception {
		String id = create(body(PROGRAMMING, "\"Clean Code\"", "1500000", "20", "2027-05-03", "2027-06-14"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("DRAFT"))
				.andExpect(jsonPath("$.topicName").value("Programming"))
				.andExpect(jsonPath("$.seatsLeft").value(20))
				.andReturn().getResponse().getContentAsString();

		mvc.perform(get("/api/admin/courses/{id}", (String) JsonPath.read(id, "$.id"))
				.header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Clean Code"))
				.andExpect(jsonPath("$.price").value(1500000));
	}

	@Test
	void onlyAdminsMayManageCourses() throws Exception {
		String json = body(PROGRAMMING, "\"Clean Code\"", "1500000", "20", "2027-05-03", "2027-06-14");

		mvc.perform(post("/api/admin/courses").contentType(MediaType.APPLICATION_JSON).content(json))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/admin/courses").header(HttpHeaders.AUTHORIZATION, tokens.student())
				.contentType(MediaType.APPLICATION_JSON).content(json))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.messageKey").value("common.error.forbidden"));
	}

	@Test
	void eachInvalidFieldIsReported() throws Exception {
		create(body(PROGRAMMING, "\"\"", "1.5", "0", "2027-05-03", "2027-06-14"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.length()").value(3))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'title')].messageKey").value("common.validation.required"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'price')].message")
						.value("Must be a whole amount in VND, at most 12 digits."))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'totalSeats')].message").value("Must be at least 1."));
	}

	@Test
	void rulesAcrossFieldsAndReferencesAreChecked() throws Exception {
		create(body(PROGRAMMING, "\"Clean Code\"", "1500000", "20", "2027-06-14", "2027-05-03"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("course-admin.error.endsBeforeStarts"));
		create(body(UNKNOWN, "\"Clean Code\"", "1500000", "20", "2027-05-03", "2027-06-14"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("course-admin.error.topicNotFound"));
		mvc.perform(get("/api/admin/courses/{id}", UNKNOWN).header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.messageKey").value("common.error.notFound"));
	}

	@Test
	void totalSeatsCannotDropBelowTheReservedSeats() throws Exception {
		String id = createdId("Seat Guard");
		jdbc.update("UPDATE course SET reserved_seats = 5 WHERE id = ?::uuid", id); // the saga does this from step 5.2

		mvc.perform(put("/api/admin/courses/{id}", id).header(HttpHeaders.AUTHORIZATION, tokens.admin())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body(PROGRAMMING, "\"Seat Guard\"", "1500000", "4", "2027-05-03", "2027-06-14")))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.message").value("Total seats cannot be lower than the 5 seats already reserved."));
	}

	@Test
	void publishAndUnpublishFollowTheLifecycle() throws Exception {
		String id = createdId("Lifecycle");

		action(id, "publish").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
		action(id, "publish").andExpect(status().isConflict())
				.andExpect(jsonPath("$.messageKey").value("course-admin.error.alreadyPublished"));
		action(id, "unpublish").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNPUBLISHED"));
		action(id, "unpublish").andExpect(status().isConflict())
				.andExpect(jsonPath("$.messageKey").value("course-admin.error.notPublished"));
	}

	@Test
	void theCourseTableShowsEveryStatusNewestFirst() throws Exception {
		createdId("Newest Listed");

		list("").andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].title").value("Newest Listed"))
				.andExpect(jsonPath("$.content[0].status").value("DRAFT"))
				.andExpect(jsonPath("$.page.size").value(12));
		list("?status=UNPUBLISHED&q=spreadsheet")
				.andExpect(jsonPath("$.content[*].title").value(contains("Spreadsheet Tricks")));
		list("?status=DRAFT")
				.andExpect(jsonPath("$.content[*].status").value(everyItem(is("DRAFT"))))
				.andExpect(jsonPath("$.content[*].title").value(hasItem("Product Management 101")));
		list("?status=ARCHIVED").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.badRequest"));
		mvc.perform(get("/api/admin/courses").header(HttpHeaders.AUTHORIZATION, tokens.student()))
				.andExpect(status().isForbidden());
	}

	@Test
	void anyLoggedInUserCanListTheTopics() throws Exception {
		mvc.perform(get("/api/topics").header(HttpHeaders.AUTHORIZATION, tokens.student()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].name").value(contains("Business", "Data", "Design", "Programming")));
	}

	private String createdId(String title) throws Exception {
		String json = create(body(PROGRAMMING, "\"" + title + "\"", "1500000", "20", "2027-05-03", "2027-06-14"))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.id");
	}

	private ResultActions create(String json) throws Exception {
		return mvc.perform(post("/api/admin/courses").header(HttpHeaders.AUTHORIZATION, tokens.admin())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions list(String query) throws Exception {
		return mvc.perform(get("/api/admin/courses" + query).header(HttpHeaders.AUTHORIZATION, tokens.admin()));
	}

	private ResultActions action(String id, String action) throws Exception {
		return mvc.perform(post("/api/admin/courses/{id}/" + action, id).header(HttpHeaders.AUTHORIZATION,
				tokens.admin()));
	}

	private static String body(String topicId, String title, String price, String seats, String startsOn,
			String endsOn) {
		return """
				{"topicId": "%s", "title": %s, "description": "Readable, testable code.", "instructor": "Minh Pham",
				"price": %s, "totalSeats": %s, "startsOn": "%s", "endsOn": "%s"}"""
				.formatted(topicId, title, price, seats, startsOn, endsOn);
	}
}
