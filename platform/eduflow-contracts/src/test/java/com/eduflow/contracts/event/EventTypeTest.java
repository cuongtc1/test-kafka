package com.eduflow.contracts.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.eduflow.contracts.EventTopics;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventTypeTest {

	private static final UUID ENROLLMENT_ID = UUID.randomUUID();
	private static final UUID COURSE_ID = UUID.randomUUID();
	private static final UUID STUDENT_ID = UUID.randomUUID();

	@Test
	void everyPayloadClassHasExactlyOneEventType() {
		List<Class<?>> permitted = Arrays.asList(EventPayload.class.getPermittedSubclasses());
		List<Class<?>> registered = Arrays.stream(EventType.values()).<Class<?>>map(EventType::payloadClass).toList();

		assertThat(registered).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(permitted);
	}

	@Test
	void typeNameIsTheSimpleClassName() {
		for (EventType type : EventType.values()) {
			assertThat(type.typeName()).as(type.name()).isEqualTo(type.payloadClass().getSimpleName());
		}
	}

	@Test
	void everyEventGoesToAKnownTopicWithAValidVersion() {
		for (EventType type : EventType.values()) {
			assertThat(EventTopics.ALL).as(type.name()).contains(type.topic());
			assertThat(type.version()).as(type.name()).isPositive();
		}
	}

	@Test
	void looksUpByPayloadAndByTypeName() {
		var payload = new EnrollmentRequested(ENROLLMENT_ID, COURSE_ID, STUDENT_ID);

		assertThat(EventType.of(payload)).isEqualTo(EventType.ENROLLMENT_REQUESTED);
		assertThat(EventType.fromTypeName("EnrollmentRequested")).isEqualTo(EventType.ENROLLMENT_REQUESTED);
		assertThatIllegalArgumentException().isThrownBy(() -> EventType.fromTypeName("SomethingHappened"));
	}

	@Test
	void keyIsTheRootEntityOfTheTopic() {
		assertThat(new EnrollmentRequested(ENROLLMENT_ID, COURSE_ID, STUDENT_ID).key())
				.isEqualTo(ENROLLMENT_ID.toString());
		assertThat(new PaymentFailed(ENROLLMENT_ID, COURSE_ID, "saga.error.paymentDeclined").key())
				.as("payment topic is keyed by enrollment").isEqualTo(ENROLLMENT_ID.toString());
		assertThat(new SeatReserved(ENROLLMENT_ID, COURSE_ID, STUDENT_ID, BigDecimal.TEN).key())
				.as("course topic is keyed by course").isEqualTo(COURSE_ID.toString());
	}

	@Test
	void requiredFieldsMustNotBeNull() {
		assertThatNullPointerException().isThrownBy(() -> new SeatRejected(ENROLLMENT_ID, COURSE_ID, null))
				.withMessage("reasonCode");
	}
}
