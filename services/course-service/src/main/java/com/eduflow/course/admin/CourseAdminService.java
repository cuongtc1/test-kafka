package com.eduflow.course.admin;

import static com.eduflow.course.domain.CourseSpecifications.hasStatus;
import static com.eduflow.course.domain.CourseSpecifications.inTopic;
import static com.eduflow.course.domain.CourseSpecifications.matchesText;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.common.outbox.OutboxWriter;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.CourseUpdated;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Course management for admins (SCR08).
 *
 * <p>
 * Every method is one transaction, which is also one <em>persistence context</em>: the entities loaded in it are
 * managed, so changing them is enough. Hibernate writes the changes at the <em>flush</em>, which happens at commit, or
 * earlier when a query needs up-to-date rows, or when {@code flush()} is called.
 *
 * <p>
 * Changes students can see are announced to the other services, through the outbox (the event is saved in the same
 * transaction, and the outbox relay sends it to Kafka): publishing, unpublishing, and editing a published course. Drafts and unpublished courses stay private;
 * the {@link CoursePublished} sent when one is published carries its full state.
 */
@Service
public class CourseAdminService {

	/** Newest first, the id as a tie-breaker for a stable order across pages. */
	static final Sort ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final CourseRepository courses;
	private final TopicRepository topics;
	private final OutboxWriter outbox;

	public CourseAdminService(CourseRepository courses, TopicRepository topics, OutboxWriter outbox) {
		this.courses = courses;
		this.topics = topics;
		this.outbox = outbox;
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
		Course course = change(id, changed -> changed.update(topic, request.title(), request.description(),
				request.instructor(), request.price(), request.totalSeats(), request.startsOn(), request.endsOn()));
		if (course.getStatus() == CourseStatus.PUBLISHED) {
			outbox.add(updated(course, true));
		}
		return CourseAdminResponse.of(course);
	}

	@Transactional
	public CourseAdminResponse publish(UUID id) {
		Course course = change(id, Course::publish);
		// Saved in the outbox with the change: it reaches Kafka only if the transaction commits
		outbox.add(new CoursePublished(course.getId(), course.getTitle(), course.getPrice(),
				course.getTotalSeats()));
		return CourseAdminResponse.of(course);
	}

	@Transactional
	public CourseAdminResponse unpublish(UUID id) {
		Course course = change(id, Course::unpublish);
		outbox.add(updated(course, false));
		return CourseAdminResponse.of(course);
	}

	/** Loads and changes a course. No {@code save()}: dirty checking finds the change. */
	private Course change(UUID id, Consumer<Course> change) {
		Course course = find(id);
		change.accept(course);
		try {
			// Flush now rather than at commit: @LastModifiedDate is set just before the UPDATE, and the answer must
			// show it. It is also where the @Version check runs, so a conflict can still become a clear 409 here.
			courses.flush();
		}
		catch (ObjectOptimisticLockingFailureException e) {
			// A seat was reserved (or another admin saved) between our read and our UPDATE
			throw BusinessException.conflict(CourseMessageKey.ADMIN_CHANGED_MEANWHILE);
		}
		return course;
	}

	private static CourseUpdated updated(Course course, boolean published) {
		return new CourseUpdated(course.getId(), course.getTitle(), course.getPrice(), course.getTotalSeats(),
				published);
	}

	private Course find(UUID id) {
		return courses.findById(id).orElseThrow(() -> BusinessException.notFound(CommonMessageKey.NOT_FOUND));
	}

	private Topic topic(UUID id) {
		return topics.findById(id).orElseThrow(() -> BusinessException.badRequest(CourseMessageKey.ADMIN_TOPIC_NOT_FOUND));
	}
}
