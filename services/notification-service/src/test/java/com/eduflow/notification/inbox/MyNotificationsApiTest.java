package com.eduflow.notification.inbox;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.eduflow.notification.IntegrationTest;
import com.eduflow.notification.TestTokens;
import com.eduflow.notification.domain.Notification;
import com.eduflow.notification.domain.NotificationRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** /api/notifications through the real security chain. Each test uses its own user. */
@IntegrationTest
class MyNotificationsApiTest {

	private static final String PATH = "/api/notifications";
	private static final UUID COURSE = UUID.fromString("00000000-0000-7000-8000-000000000203");
	private static final Instant T0 = Instant.parse("2026-12-01T08:00:00Z");

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private EduflowSecurityProperties security;

	@Autowired
	private NotificationRepository notifications;

	private MockMvc mvc;
	private TestTokens tokens;
	private final UUID user = UUID.randomUUID();

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		tokens = new TestTokens(security);
	}

	@Test
	void theListIsNewestFirstWithRenderedTexts() throws Exception {
		notifications.save(Notification.welcome(user, "Lan Pham", T0));
		notifications.save(Notification.enrollmentConfirmed(user, COURSE, "Apache Kafka for Developers",
				T0.plusSeconds(60)));
		notifications.save(Notification.enrollmentCancelled(user, COURSE, "Apache Kafka for Developers",
				"saga.error.seatUnavailable", T0.plusSeconds(120)));
		notifications.save(Notification.welcome(UUID.randomUUID(), "Someone Else", T0));

		call(get(PATH + "?size=2")).andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].type").value("ENROLLMENT_CANCELLED"))
				.andExpect(jsonPath("$.content[0].title").value("Enrollment cancelled"))
				.andExpect(jsonPath("$.content[0].body").value(
						"Your enrollment in Apache Kafka for Developers was cancelled. All seats of this course are taken."))
				.andExpect(jsonPath("$.content[0].courseId").value(COURSE.toString()))
				.andExpect(jsonPath("$.content[0].read").value(false))
				.andExpect(jsonPath("$.content[1].body")
						.value("You are enrolled in Apache Kafka for Developers. Enjoy the course."));

		call(get(PATH + "?page=1&size=2")).andExpect(jsonPath("$.content[0].title").value("Welcome to EduFlow"))
				.andExpect(jsonPath("$.content[0].body")
						.value("Your account is ready, Lan Pham. Browse the catalog to find your first course."))
				.andExpect(jsonPath("$.content[0].courseId").doesNotExist());
	}

	@Test
	void readingOneLowersTheCounter() throws Exception {
		Notification first = notifications.save(Notification.welcome(user, "Lan Pham", T0));
		notifications.save(Notification.enrollmentConfirmed(user, COURSE, "Apache Kafka for Developers", T0));
		call(get(PATH + "/unread-count")).andExpect(jsonPath("$.count").value(2));

		call(post(PATH + "/" + first.getId() + "/read")).andExpect(status().isNoContent());
		call(post(PATH + "/" + first.getId() + "/read")).andExpect(status().isNoContent()); // again: no change

		call(get(PATH + "/unread-count")).andExpect(jsonPath("$.count").value(1));
	}

	@Test
	void someoneElsesNotificationIsNotFound() throws Exception {
		Notification theirs = notifications.save(Notification.welcome(UUID.randomUUID(), "Someone Else", T0));

		call(post(PATH + "/" + theirs.getId() + "/read")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.messageKey").value("common.error.notFound"));
	}

	@Test
	void markAllAsReadSaysHowMany() throws Exception {
		notifications.save(Notification.welcome(user, "Lan Pham", T0));
		notifications.save(Notification.enrollmentConfirmed(user, COURSE, "Apache Kafka for Developers", T0));

		call(post(PATH + "/read-all")).andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(2))
				.andExpect(jsonPath("$.messageKey").value("notifications.success.allRead"))
				.andExpect(jsonPath("$.message").value("2 notifications marked as read."));
		call(post(PATH + "/read-all")).andExpect(jsonPath("$.message").value("No notification was unread."));
		call(get(PATH + "/unread-count")).andExpect(jsonPath("$.count").value(0));
	}

	@Test
	void anonymousCallersAreRejected() throws Exception {
		mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
		mvc.perform(post(PATH + "/read-all")).andExpect(status().isUnauthorized());
	}

	private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, tokens.student(user)));
	}
}
