package com.eduflow.enrollment.mine;

import com.eduflow.common.security.AuthenticatedUser;
import com.eduflow.common.security.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * "My courses" (SCR05) and the status on the course detail (SCR04). Students only, and only their own enrollments: the
 * student comes from the token, never from the request.
 *
 * <p>
 * The page polls this while an enrollment is PENDING, to show the saga's outcome as soon as it is stored. No paging: a
 * student has a handful of enrollments.
 */
@RestController
@RequestMapping("/api/enrollments")
@PreAuthorize("hasRole('STUDENT')")
public class MyEnrollmentsController {

	private final MyEnrollmentsService myEnrollments;

	public MyEnrollmentsController(MyEnrollmentsService myEnrollments) {
		this.myEnrollments = myEnrollments;
	}

	@GetMapping("/mine")
	public List<MyEnrollmentResponse> mine(@RequestParam(required = false) UUID courseId,
			@CurrentUser AuthenticatedUser student) {
		return myEnrollments.list(student.id(), courseId);
	}
}
