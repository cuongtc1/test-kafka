package com.eduflow.enrollment.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.enrollment.IntegrationTest;
import com.eduflow.enrollment.TestTokens;
import com.jayway.jsonpath.JsonPath;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * The native SQL of the dashboard against real PostgreSQL. Other tests add enrollments to the same database, so the
 * counts are compared before and after this test's own rows.
 */
@IntegrationTest
class DashboardApiTest {

	private static final String PATH = "/api/admin/dashboard/enrollments";
	private static final ZoneId HCM = ZoneId.of("Asia/Ho_Chi_Minh"); // UTC+7, no daylight saving
	private static final UUID SEED_STUDENT = UUID.fromString("00000000-0000-7000-8000-000000000011");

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
	void theCardsCountEachStatusOfThePeriod() throws Exception {
		Map<String, Object> before = stats("WEEK");
		Instant twoDaysAgo = Instant.now().minus(2, ChronoUnit.DAYS);
		insert("CONFIRMED", null, twoDaysAgo, SEED_STUDENT);
		insert("CONFIRMED", null, twoDaysAgo, SEED_STUDENT);
		insert("CANCELLED", "saga.error.seatUnavailable", twoDaysAgo, SEED_STUDENT);
		insert("PENDING", null, twoDaysAgo, SEED_STUDENT);
		insert("CONFIRMED", null, Instant.now().minus(40, ChronoUnit.DAYS), SEED_STUDENT); // outside 7 days

		Map<String, Object> after = stats("WEEK");
		assertThat(delta(before, after, "total")).isEqualTo(4);
		assertThat(delta(before, after, "confirmed")).isEqualTo(2);
		assertThat(delta(before, after, "cancelled")).isEqualTo(1);
		assertThat(delta(before, after, "pending")).isEqualTo(1);
		double confirmed = ((Number) after.get("confirmed")).doubleValue();
		double cancelled = ((Number) after.get("cancelled")).doubleValue();
		assertThat(((Number) after.get("successRate")).doubleValue()).isEqualTo(confirmed / (confirmed + cancelled));
		assertThat(after.get("from")).isNotNull();

		Map<String, Object> all = stats("ALL");
		assertThat(all.get("from")).isNull();
		assertThat(((Number) all.get("total")).longValue()).isGreaterThan(((Number) after.get("total")).longValue());
	}

	@Test
	void eachDayIsACalendarDayInTheAdminsTimeZone() throws Exception {
		LocalDate today = LocalDate.now(HCM);
		// 00:30 in Ho Chi Minh City two days ago = 17:30 UTC the day before: a different day per zone
		Instant earlyMorning = today.minusDays(2).atTime(0, 30).atZone(HCM).toInstant();
		List<Map<String, Object>> hcmBefore = daily("Asia/Ho_Chi_Minh");
		List<Map<String, Object>> utcBefore = daily("UTC");

		insert("CONFIRMED", null, earlyMorning, SEED_STUDENT);

		List<Map<String, Object>> hcm = daily("Asia/Ho_Chi_Minh");
		assertThat(hcm).hasSize(14);
		assertThat(hcm.getLast().get("day")).isEqualTo(today.toString());
		int hcmIndex = 11; // today is 13, two days ago is 11
		assertThat(delta(hcmBefore.get(hcmIndex), hcm.get(hcmIndex), "confirmed")).isEqualTo(1);
		List<Map<String, Object>> utc = daily("UTC");
		int utcIndex = utc.size() - 1 - (int) ChronoUnit.DAYS.between(earlyMorning.atZone(ZoneId.of("UTC")).toLocalDate(),
				LocalDate.now(ZoneId.of("UTC")));
		assertThat(delta(utcBefore.get(utcIndex), utc.get(utcIndex), "confirmed")).isEqualTo(1);
		assertThat(utc.get(utcIndex).get("day")).isEqualTo(today.minusDays(3).toString());
	}

	@Test
	void theLatestEnrollmentsNameTheStudentWhenKnown() throws Exception {
		Instant soon = Instant.now().plus(1, ChronoUnit.HOURS); // newer than any other test's rows
		insert("CANCELLED", "saga.error.cardExpired", soon, SEED_STUDENT);
		UUID unknown = UUID.randomUUID();
		insert("PENDING", null, soon.plusSeconds(1), unknown);

		mvc.perform(get(PATH + "/latest").header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].studentId").value(unknown.toString()))
				.andExpect(jsonPath("$[0].studentName").doesNotExist())
				.andExpect(jsonPath("$[1].studentName").value("An Nguyen"))
				.andExpect(jsonPath("$[1].studentEmail").value("student1@eduflow.local"))
				.andExpect(jsonPath("$[1].status").value("CANCELLED"))
				.andExpect(jsonPath("$[1].reason").value("The card used for the payment has expired. The seat was released."));
	}

	@Test
	void anUnknownTimeZoneIsABadRequest() throws Exception {
		mvc.perform(get(PATH + "?zone=Mars/Base").header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Unknown time zone: Mars/Base."));
	}

	@Test
	void onlyAdminsMaySeeTheDashboard() throws Exception {
		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.student())).andExpect(status().isForbidden());
		mvc.perform(get(PATH + "/latest")).andExpect(status().isUnauthorized());
	}

	private Map<String, Object> stats(String period) throws Exception {
		String json = mvc.perform(get(PATH + "?period=" + period + "&zone=Asia/Ho_Chi_Minh")
				.header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isOk()).andReturn()
				.getResponse().getContentAsString();
		return JsonPath.read(json, "$");
	}

	private List<Map<String, Object>> daily(String zone) throws Exception {
		String json = mvc.perform(get(PATH + "/daily?zone=" + zone).header(HttpHeaders.AUTHORIZATION, tokens.admin()))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$");
	}

	private static long delta(Map<String, Object> before, Map<String, Object> after, String field) {
		return ((Number) after.get(field)).longValue() - ((Number) before.get(field)).longValue();
	}

	/** A fresh course each time: the one-active-enrollment index never gets in the way. */
	private void insert(String status, String reasonCode, Instant createdAt, UUID studentId) {
		jdbc.update("""
				INSERT INTO enrollment (id, course_id, student_id, status, reason_code, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				""", UUID.randomUUID(), UUID.randomUUID(), studentId, status, reasonCode, Timestamp.from(createdAt),
				Timestamp.from(createdAt));
	}
}
