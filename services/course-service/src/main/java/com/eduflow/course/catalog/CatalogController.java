package com.eduflow.course.catalog;

import com.eduflow.common.message.CommonValidation;
import jakarta.validation.constraints.Size;
import java.util.List;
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

	/** The most course ids one summaries call accepts, like the page size cap. */
	static final int MAX_IDS = 50;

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

	/**
	 * {@code ?ids=a,b,c}: the courses of a student's enrollments, in one call instead of one per course. A literal path
	 * segment wins over {@code /{id}}, so "summaries" is never read as an id.
	 */
	@GetMapping("/summaries")
	public List<CourseSummaryResponse> summaries(
			@RequestParam @Size(max = MAX_IDS, message = CommonValidation.TOO_LONG) List<UUID> ids) {
		return catalog.summaries(ids);
	}

	@GetMapping("/{id}")
	public CourseDetailResponse get(@PathVariable UUID id) {
		return catalog.get(id);
	}
}
