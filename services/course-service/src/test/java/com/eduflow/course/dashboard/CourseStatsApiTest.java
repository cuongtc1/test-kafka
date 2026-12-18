package com.eduflow.course.dashboard;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.course.IntegrationTest;
import com.eduflow.course.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The one native query of the course card gives the same figures as simple separate queries. */
@IntegrationTest
class CourseStatsApiTest {

	private static final String PATH = "/api/admin/dashboard/courses";

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void theCardMatchesTheTable() throws Exception {
		MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		TestTokens tokens = new TestTokens(security);

		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isOk())
				.andExpect(jsonPath("$.published").value(count("PUBLISHED")))
				.andExpect(jsonPath("$.drafts").value(count("DRAFT")))
				.andExpect(jsonPath("$.unpublished").value(count("UNPUBLISHED")))
				.andExpect(jsonPath("$.reservedSeats").value(sum("reserved_seats")))
				.andExpect(jsonPath("$.totalSeats").value(sum("total_seats")));

		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.student())).andExpect(status().isForbidden());
	}

	private int count(String status) {
		return jdbc.queryForObject("SELECT count(*) FROM course WHERE status = ?", Integer.class, status);
	}

	private int sum(String column) {
		return jdbc.queryForObject("SELECT COALESCE(SUM(" + column + "), 0) FROM course WHERE status = 'PUBLISHED'",
				Integer.class);
	}
}
