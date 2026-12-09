package com.eduflow.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class EventTopicsTest {

	@Test
	void topicNamesFollowTheNamingConvention() {
		assertThat(EventTopics.ALL).hasSize(4).doesNotHaveDuplicates()
				.allMatch(topic -> topic.matches("eduflow\\.[a-z]+\\.events"));
	}

	@Test
	void dltAppendsTheSuffix() {
		assertThat(EventTopics.dlt(EventTopics.PAYMENT_EVENTS)).isEqualTo("eduflow.payment.events.DLT");
	}

	@Test
	void dltRejectsUnknownTopics() {
		assertThatIllegalArgumentException().isThrownBy(() -> EventTopics.dlt("eduflow.unknown.events"));
		assertThatIllegalArgumentException().as("no DLT of a DLT")
				.isThrownBy(() -> EventTopics.dlt(EventTopics.dlt(EventTopics.USER_EVENTS)));
	}
}
