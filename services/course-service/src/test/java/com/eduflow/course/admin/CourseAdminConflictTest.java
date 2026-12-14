package com.eduflow.course.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.error.ErrorType;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.course.CourseMessageKey;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.Topic;
import com.eduflow.course.domain.TopicRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/** A seat reserved between the admin's read and write turns into a clear 409, not a 500. */
class CourseAdminConflictTest {

	private final CourseRepository courses = mock(CourseRepository.class);
	private final OutboxWriter outbox = mock(OutboxWriter.class);
	private final CourseAdminService admin = new CourseAdminService(courses, mock(TopicRepository.class), outbox);

	@Test
	void aVersionConflictAtTheFlushIsReportedAsChangedMeanwhile() {
		UUID id = UUID.randomUUID();
		var course = new Course(new Topic("Programming"), "Java", "Basics", "Minh", BigDecimal.TEN, 10,
				LocalDate.of(2027, 5, 3), LocalDate.of(2027, 6, 14));
		when(courses.findById(id)).thenReturn(Optional.of(course));
		doThrow(new ObjectOptimisticLockingFailureException(Course.class, id)).when(courses).flush();

		assertThatThrownBy(() -> admin.publish(id)).isInstanceOfSatisfying(BusinessException.class, e -> {
			assertThat(e.getType()).isEqualTo(ErrorType.CONFLICT);
			assertThat(e.getMessageKey())
					.isEqualTo(CourseMessageKey.ADMIN_CHANGED_MEANWHILE);
		});
		verifyNoInteractions(outbox);
	}
}
