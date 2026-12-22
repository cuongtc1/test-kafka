package com.eduflow.notification.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The stream before the first event: no Spring context, no Kafka. */
class EventFeedTest {

	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new EventStreamController(new EventFeed())).build();

	@Test
	void aPageThatOpensBeforeAnyEventHearsFromTheServerAtOnce() throws Exception {
		String received = mvc.perform(get("/api/admin/events/stream")).andExpect(request().asyncStarted())
				.andReturn().getResponse().getContentAsString();

		assertThat(received).isEqualTo(":connected\n\n");
	}
}
