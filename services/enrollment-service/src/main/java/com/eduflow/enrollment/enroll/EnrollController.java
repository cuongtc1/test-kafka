package com.eduflow.enrollment.enroll;

import com.eduflow.common.message.CommonValidation;
import com.eduflow.common.security.AuthenticatedUser;
import com.eduflow.common.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The Enroll button of the course detail (SCR04). Students only. */
@RestController
@RequestMapping("/api/enrollments")
@PreAuthorize("hasRole('STUDENT')")
public class EnrollController {

	private final EnrollService enrollService;

	public EnrollController(EnrollService enrollService) {
		this.enrollService = enrollService;
	}

	/**
	 * 202 Accepted, not 201 Created: the enrollment exists, but the answer to "am I in?" comes later, when the saga
	 * finishes. The student is the one in the token, never a field of the body.
	 */
	@PostMapping
	@ResponseStatus(HttpStatus.ACCEPTED)
	public EnrollmentResponse enroll(@Valid @RequestBody EnrollRequest request, @CurrentUser AuthenticatedUser student) {
		return enrollService.enroll(request.courseId(), student.id());
	}

	public record EnrollRequest(@NotNull(message = CommonValidation.REQUIRED) UUID courseId) {
	}
}
