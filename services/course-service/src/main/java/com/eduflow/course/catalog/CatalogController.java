package com.eduflow.course.catalog;

import com.eduflow.common.message.CommonValidation;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The course catalog (SCR03) and course detail (SCR04), for any logged-in user.
 *
 * <p>
 * {@link Pageable} is built by Spring Data from {@code ?page=0&size=12} (defaults and the 50 cap in
 * {@code application.yml}). A {@link Page} is written as {@code {"content": [...], "page": {"size", "number",
 * "totalElements", "totalPages"}}} ({@code serialization-mode: via-dto}), a stable shape for the frontend.
 */
@RestController
@RequestMapping("/api/courses")
public class CatalogController {

	private final CatalogService catalog;

	public CatalogController(CatalogService catalog) {
		this.catalog = catalog;
	}

	/** {@code q}: text in the title or the instructor. {@code topicId}: one topic. Both optional. */
	@GetMapping
	public Page<CatalogCourseResponse> search(
			@RequestParam(required = false) @Size(max = 100, message = CommonValidation.TOO_LONG) String q,
			@RequestParam(required = false) UUID topicId, Pageable pageable) {
		return catalog.search(q, topicId, pageable);
	}

	@GetMapping("/{id}")
	public CourseDetailResponse get(@PathVariable UUID id) {
		return catalog.get(id);
	}
}
