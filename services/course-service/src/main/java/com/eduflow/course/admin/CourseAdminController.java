package com.eduflow.course.admin;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Course management (SCR08). Admins only: a student's token gets 403, no token gets 401. The course list comes with
 * the catalog in step 3.3.
 */
@RestController
@RequestMapping("/api/admin/courses")
@PreAuthorize("hasRole('ADMIN')")
public class CourseAdminController {

	private final CourseAdminService admin;

	public CourseAdminController(CourseAdminService admin) {
		this.admin = admin;
	}

	@GetMapping("/{id}")
	public CourseAdminResponse get(@PathVariable UUID id) {
		return admin.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CourseAdminResponse create(@Valid @RequestBody CourseRequest request) {
		return admin.create(request);
	}

	@PutMapping("/{id}")
	public CourseAdminResponse update(@PathVariable UUID id, @Valid @RequestBody CourseRequest request) {
		return admin.update(id, request);
	}

	@PostMapping("/{id}/publish")
	public CourseAdminResponse publish(@PathVariable UUID id) {
		return admin.publish(id);
	}

	@PostMapping("/{id}/unpublish")
	public CourseAdminResponse unpublish(@PathVariable UUID id) {
		return admin.unpublish(id);
	}
}
