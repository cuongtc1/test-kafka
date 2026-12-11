package com.eduflow.course.admin;

import com.eduflow.common.message.CommonValidation;
import com.eduflow.course.CourseValidation;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Body of {@code POST /api/admin/courses} and {@code PUT /api/admin/courses/{id}} (SCR08 dialog). Field formats are
 * checked here; rules that need more than one field or the stored course (end date, reserved seats) live in
 * {@code Course}.
 *
 * @param price VND, whole number
 */
public record CourseRequest(@NotNull(message = CommonValidation.REQUIRED) UUID topicId,
		@NotBlank(message = CommonValidation.REQUIRED) @Size(max = 120, message = CommonValidation.TOO_LONG) String title,
		@NotBlank(message = CommonValidation.REQUIRED)
		@Size(max = 2000, message = CommonValidation.TOO_LONG) String description,
		@NotBlank(message = CommonValidation.REQUIRED)
		@Size(max = 100, message = CommonValidation.TOO_LONG) String instructor,
		@NotNull(message = CommonValidation.REQUIRED) @PositiveOrZero(message = CourseValidation.NEGATIVE_PRICE)
		@Digits(integer = 12, fraction = 0, message = CourseValidation.WHOLE_AMOUNT) BigDecimal price,
		@NotNull(message = CommonValidation.REQUIRED)
		@Min(value = 1, message = CourseValidation.TOO_FEW_SEATS) Integer totalSeats,
		@NotNull(message = CommonValidation.REQUIRED) LocalDate startsOn,
		@NotNull(message = CommonValidation.REQUIRED) LocalDate endsOn) {
}
