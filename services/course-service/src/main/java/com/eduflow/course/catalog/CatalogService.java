package com.eduflow.course.catalog;

import static com.eduflow.course.domain.CourseSpecifications.hasStatus;
import static com.eduflow.course.domain.CourseSpecifications.inTopic;
import static com.eduflow.course.domain.CourseSpecifications.matchesText;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.CourseStatus;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The student catalog (SCR03) and course detail (SCR04): published courses only. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

	/**
	 * Soonest start first. The id comes last so that two courses with the same date and title keep the same order on
	 * every request: without a total order, a row could appear on two pages, or on none.
	 */
	static final Sort ORDER = Sort.by("startsOn", "title", "id");

	private final CourseRepository courses;

	public CatalogService(CourseRepository courses) {
		this.courses = courses;
	}

	/** Only the page number and size are taken from {@code pageable}; the order is always {@link #ORDER}. */
	public Page<CatalogCourseResponse> search(String text, UUID topicId, Pageable pageable) {
		Specification<Course> filter = Specification.allOf(hasStatus(CourseStatus.PUBLISHED), inTopic(topicId),
				matchesText(text));
		var page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDER);
		return courses.findAll(filter, page).map(CatalogCourseResponse::of);
	}

	/**
	 * Published and unpublished courses: a student may hold an enrollment in a course that was unpublished since.
	 * Drafts stay hidden (nobody can have enrolled in one). Unknown ids are left out; the order is not guaranteed.
	 */
	public List<CourseSummaryResponse> summaries(Collection<UUID> ids) {
		return courses.findWithTopicByIdIn(ids).stream()
				.filter(course -> course.getStatus() != CourseStatus.DRAFT)
				.map(CourseSummaryResponse::of)
				.toList();
	}

	/** A draft or unpublished course answers 404, as if it did not exist. */
	public CourseDetailResponse get(UUID id) {
		return courses.findWithTopic(id, CourseStatus.PUBLISHED)
				.map(CourseDetailResponse::of)
				.orElseThrow(() -> BusinessException.notFound(CommonMessageKey.NOT_FOUND));
	}
}
