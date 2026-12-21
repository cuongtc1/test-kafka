package com.eduflow.enrollment.admin;

import com.eduflow.common.message.CommonValidation;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Enrollment management (SCR09). Admins only: a student's token gets 403, no token gets 401. */
@RestController
@RequestMapping("/api/admin/enrollments")
@PreAuthorize("hasRole('ADMIN')")
public class EnrollmentAdminController {

	private final EnrollmentAdminService admin;
	private final AdminCancelService cancellations;

	public EnrollmentAdminController(EnrollmentAdminService admin, AdminCancelService cancellations) {
		this.admin = admin;
		this.cancellations = cancellations;
	}

	/**
	 * {@code ?status=CANCELLED&courseId=...&student=binh&page=0&size=20}, every filter optional, newest first.
	 * {@code student} matches the name or the email.
	 */
	@GetMapping
	public Page<AdminEnrollmentResponse> search(@RequestParam(required = false) EnrollmentStatus status,
			@RequestParam(required = false) UUID courseId,
			@RequestParam(required = false) @Size(max = 100, message = CommonValidation.TOO_LONG) String student,
			Pageable pageable) {
		return admin.search(status, courseId, student, pageable);
	}

	@GetMapping("/{id}")
	public EnrollmentDetailResponse get(@PathVariable UUID id) {
		return admin.get(id);
	}

	/** Only while PENDING, 409 otherwise. The seat is released a moment later, by course-service. */
	@PostMapping("/{id}/cancel")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(@PathVariable UUID id) {
		cancellations.cancel(id);
	}
}
