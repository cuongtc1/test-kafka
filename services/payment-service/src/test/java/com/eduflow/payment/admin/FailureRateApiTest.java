package com.eduflow.payment.admin;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.payment.IntegrationTest;
import com.eduflow.payment.TestTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** GET / PUT /api/admin/payments/failure-rate through the real security chain. */
@IntegrationTest
class FailureRateApiTest {

	private static final String PATH = "/api/admin/payments/failure-rate";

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
	void anAdminChangesTheRateAndReadsItBack() throws Exception {
		change("{\"failureRate\": 0.35}").andExpect(status().isOk())
				.andExpect(jsonPath("$.failureRate").value(0.35))
				.andExpect(jsonPath("$.updatedAt").isNotEmpty());

		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.admin())).andExpect(status().isOk())
				.andExpect(jsonPath("$.failureRate").value(0.35));
	}

	@Test
	void theRateMustBeAShareWithTwoDecimals() throws Exception {
		for (String rate : new String[] { "1.5", "-0.1", "0.125" }) {
			change("{\"failureRate\": " + rate + "}").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.fieldErrors[0].field").value("failureRate"))
					.andExpect(jsonPath("$.fieldErrors[0].message")
							.value("Must be between 0 and 1, with at most two decimals."));
		}
		change("{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].messageKey").value("common.validation.required"));
	}

	@Test
	void onlyAdminsMaySeeOrChangeTheRate() throws Exception {
		mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
		mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, tokens.student())).andExpect(status().isForbidden());
		mvc.perform(put(PATH).header(HttpHeaders.AUTHORIZATION, tokens.student())
				.contentType(MediaType.APPLICATION_JSON).content("{\"failureRate\": 1}"))
				.andExpect(status().isForbidden());
	}

	private ResultActions change(String json) throws Exception {
		return mvc.perform(put(PATH).header(HttpHeaders.AUTHORIZATION, tokens.admin())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}
}
