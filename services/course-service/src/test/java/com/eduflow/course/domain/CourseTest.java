package com.eduflow.course.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.error.ErrorType;
import com.eduflow.common.message.MessageKey;
import com.eduflow.course.CourseMessageKey;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** The business rules of a course, without a database. */
class CourseTest {

	private static final LocalDate START = LocalDate.of(2027, 5, 3);
	private static final LocalDate END = LocalDate.of(2027, 6, 14);

	private final Topic topic = new Topic("Programming");

	@Test
	void aNewCourseIsADraftWithEverySeatFree() {
		Course course = course(20);

		assertThat(course.getStatus()).isEqualTo(CourseStatus.DRAFT);
		assertThat(course.getSeatsLeft()).isEqualTo(20);
	}

	@Test
	void onlyAPublishedCourseTakesEnrollments() {
		Course course = course(20);
		assertThat(course.isOpenForEnrollment()).isFalse();

		course.publish();
		assertThat(course.isOpenForEnrollment()).isTrue();

		course.unpublish();
		assertThat(course.isOpenForEnrollment()).isFalse();
	}

	@Test
	void reservingTakesOneSeatUntilNoneIsLeft() {
		Course course = course(2);

		course.reserveSeat();
		course.reserveSeat();

		assertThat(course.getReservedSeats()).isEqualTo(2);
		assertThat(course.getSeatsLeft()).isZero();
		assertThatThrownBy(course::reserveSeat).as("the caller must reject instead")
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void releasingGivesASeatBackButNeverMoreThanWereTaken() {
		Course course = course(2);
		course.reserveSeat();

		course.releaseSeat();

		assertThat(course.getReservedSeats()).isZero();
		assertThat(course.getSeatsLeft()).isEqualTo(2);
		assertThatThrownBy(course::releaseSeat).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void theEndDateMayNotComeBeforeTheStartDate() {
		assertThatThrownBy(() -> new Course(topic, "Java", "Basics", "Minh", BigDecimal.TEN, 10, END, START))
				.satisfies(thrown -> isError(thrown, ErrorType.BAD_REQUEST, CourseMessageKey.ADMIN_ENDS_BEFORE_STARTS));
	}

	@Test
	void totalSeatsCannotDropBelowTheReservedSeats() {
		Course course = course(20);
		ReflectionTestUtils.setField(course, "reservedSeats", 5); // reserving seats is the saga's job (step 5.2)

		course.update(topic, "Java", "Basics", "Minh", BigDecimal.TEN, 5, START, END);
		assertThat(course.getSeatsLeft()).isZero();

		assertThatThrownBy(() -> course.update(topic, "Java", "Basics", "Minh", BigDecimal.TEN, 4, START, END))
				.satisfies(thrown -> {
					isError(thrown, ErrorType.BUSINESS_RULE, CourseMessageKey.ADMIN_SEATS_BELOW_RESERVED);
					assertThat(((BusinessException) thrown).getArgs()).containsExactly(5);
				});
	}

	@Test
	void publishAndUnpublishFollowTheLifecycle() {
		Course course = course(20);

		course.publish();
		assertThat(course.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
		assertThatThrownBy(course::publish)
				.satisfies(thrown -> isError(thrown, ErrorType.CONFLICT, CourseMessageKey.ADMIN_ALREADY_PUBLISHED));

		course.unpublish();
		assertThat(course.getStatus()).isEqualTo(CourseStatus.UNPUBLISHED);
		assertThatThrownBy(course::unpublish)
				.satisfies(thrown -> isError(thrown, ErrorType.CONFLICT, CourseMessageKey.ADMIN_NOT_PUBLISHED));

		course.publish(); // an unpublished course can come back
		assertThat(course.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
	}

	@Test
	void aDraftCannotBeUnpublished() {
		assertThatThrownBy(course(20)::unpublish)
				.satisfies(thrown -> isError(thrown, ErrorType.CONFLICT, CourseMessageKey.ADMIN_NOT_PUBLISHED));
	}

	private Course course(int seats) {
		return new Course(topic, "Java", "Basics", "Minh", BigDecimal.TEN, seats, START, END);
	}

	private static void isError(Throwable thrown, ErrorType type, MessageKey key) {
		assertThat(thrown).isInstanceOfSatisfying(BusinessException.class, ex -> {
			assertThat(ex.getType()).isEqualTo(type);
			assertThat(ex.getMessageKey()).isEqualTo(key);
		});
	}
}
