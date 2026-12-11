package com.eduflow.course.admin;

import static com.eduflow.course.domain.CourseSpecifications.hasStatus;
import static com.eduflow.course.domain.CourseSpecifications.inTopic;
import static com.eduflow.course.domain.CourseSpecifications.matchesText;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.course.CourseMessageKey;
import com.eduflow.course.domain.Course;
import com.eduflow.course.domain.CourseRepository;
import com.eduflow.course.domain.CourseStatus;
import com.eduflow.course.domain.Topic;
import com.eduflow.course.domain.TopicRepository;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Course management for admins (SCR08).
 *
 * <p>
 * Every method is one transaction, which is also one <em>persistence context</em>: the entities loaded in it are
 * managed, so changing them is enough. Hibernate writes the changes at the <em>flush</em>, which happens at commit, or
 * earlier when a query needs up-to-date rows, or when {@code flush()} is called.
 */
@Service
public class CourseAdminService {

	/** Newest first, the id as a tie-breaker for a stable order across pages. */
	static final Sort ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final CourseRepository courses;
	private final TopicRepository topics;

	public CourseAdminService(CourseRepository courses, TopicRepository topics) {
		this.courses = courses;
		this.topics = topics;
	}

	/** Every status, optionally filtered. Only the page number and size are taken from {@code pageable}. */
	@Transactional(readOnly = true)
	public Page<CourseAdminResponse> search(String text, UUID topicId, CourseStatus status, Pageable pageable) {
		Specification<Course> filter = Specification.allOf(hasStatus(status), inTopic(topicId), matchesText(text));
		var page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDER);
		return courses.findAll(filter, page).map(CourseAdminResponse::of);
	}

	@Transactional(readOnly = true)
	public CourseAdminResponse get(UUID id) {
		return CourseAdminResponse.of(find(id));
	}

	@Transactional
	public CourseAdminResponse create(CourseRequest request) {
		var course = new Course(topic(request.topicId()), request.title(), request.description(),
				request.instructor(), request.price(), request.totalSeats(), request.startsOn(), request.endsOn());
		// persist: the id and the audit dates are set now; the INSERT itself waits for the flush at commit
		return CourseAdminResponse.of(courses.save(course));
	}

	@Transactional
	public CourseAdminResponse update(UUID id, CourseRequest request) {
		Topic topic = topic(request.topicId());
		return change(id, course -> course.update(topic, request.title(), request.description(), request.instructor(),
				request.price(), request.totalSeats(), request.startsOn(), request.endsOn()));
	}

	@Transactional
	public CourseAdminResponse publish(UUID id) {
		return change(id, Course::publish);
	}

	@Transactional
	public CourseAdminResponse unpublish(UUID id) {
		return change(id, Course::unpublish);
	}

	/** Loads, changes, and answers with the new state. No {@code save()}: dirty checking finds the change. */
	private CourseAdminResponse change(UUID id, Consumer<Course> change) {
		Course course = find(id);
		change.accept(course);
		// Flush now rather than at commit: @LastModifiedDate is set just before the UPDATE, and the answer must show it
		courses.flush();
		return CourseAdminResponse.of(course);
	}

	private Course find(UUID id) {
		return courses.findById(id).orElseThrow(() -> BusinessException.notFound(CommonMessageKey.NOT_FOUND));
	}

	private Topic topic(UUID id) {
		return topics.findById(id).orElseThrow(() -> BusinessException.badRequest(CourseMessageKey.ADMIN_TOPIC_NOT_FOUND));
	}
}
