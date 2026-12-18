package com.eduflow.enrollment.admin;

import static com.eduflow.enrollment.domain.EnrollmentSpecifications.hasStatus;
import static com.eduflow.enrollment.domain.EnrollmentSpecifications.inCourse;
import static com.eduflow.enrollment.domain.EnrollmentSpecifications.studentMatches;

import com.eduflow.common.error.BusinessException;
import com.eduflow.enrollment.EnrollmentMessageKey;
import com.eduflow.enrollment.ReasonTexts;
import com.eduflow.enrollment.admin.EnrollmentDetailResponse.TimelineEntry;
import com.eduflow.enrollment.domain.Enrollment;
import com.eduflow.enrollment.domain.EnrollmentEvent;
import com.eduflow.enrollment.domain.EnrollmentRepository;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import com.eduflow.enrollment.domain.StudentInfo;
import com.eduflow.enrollment.domain.StudentInfoRepository;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enrollment management (SCR09): every enrollment, filtered and paged, and the timeline of one. */
@Service
@Transactional(readOnly = true)
public class EnrollmentAdminService {

	/** Newest first; the id breaks ties so a row never shows on two pages. */
	static final Sort ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final EnrollmentRepository enrollments;
	private final StudentInfoRepository students;
	private final ReasonTexts reasons;

	public EnrollmentAdminService(EnrollmentRepository enrollments, StudentInfoRepository students,
			ReasonTexts reasons) {
		this.enrollments = enrollments;
		this.students = students;
		this.reasons = reasons;
	}

	/**
	 * Two queries for the page (the rows, then a count for the page total) and one for the names of the students on
	 * it. The timeline is not touched, so the LAZY {@code events} are never loaded here: no N+1. Only the page number
	 * and size are taken from {@code pageable}; the order is always {@link #ORDER}.
	 */
	public Page<AdminEnrollmentResponse> search(EnrollmentStatus status, UUID courseId, String student,
			Pageable pageable) {
		Specification<Enrollment> filter = Specification.allOf(hasStatus(status), inCourse(courseId),
				studentMatches(student));
		Page<Enrollment> page = enrollments.findAll(filter,
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDER));
		Map<UUID, StudentInfo> names = namesOf(page.map(Enrollment::getStudentId).toSet());
		return page.map(enrollment -> toResponse(enrollment, Optional.ofNullable(names.get(enrollment.getStudentId()))));
	}

	/**
	 * The timeline comes with the enrollment in one SELECT (entity graph). Without it, reading {@code getEvents()}
	 * here would still work, because this method is a transaction, but would cost a second SELECT.
	 */
	public EnrollmentDetailResponse get(UUID id) {
		Enrollment enrollment = enrollments.findWithEventsById(id)
				.orElseThrow(() -> BusinessException.notFound(EnrollmentMessageKey.ENROLLMENT_NOT_FOUND));
		var row = toResponse(enrollment, students.findById(enrollment.getStudentId()));
		return new EnrollmentDetailResponse(row, enrollment.getEvents().stream().map(this::toEntry).toList());
	}

	private Map<UUID, StudentInfo> namesOf(Set<UUID> studentIds) {
		return students.findAllById(studentIds).stream()
				.collect(Collectors.toMap(StudentInfo::getId, Function.identity()));
	}

	private AdminEnrollmentResponse toResponse(Enrollment enrollment, Optional<StudentInfo> student) {
		return new AdminEnrollmentResponse(enrollment.getId(), enrollment.getCourseId(), enrollment.getStudentId(),
				student.map(StudentInfo::getFullName).orElse(null), student.map(StudentInfo::getEmail).orElse(null),
				enrollment.getStatus(), enrollment.getReasonCode(), reasons.of(enrollment.getReasonCode()),
				enrollment.getCreatedAt(), enrollment.getUpdatedAt());
	}

	private TimelineEntry toEntry(EnrollmentEvent event) {
		return new TimelineEntry(event.getEventId(), event.getType(), event.getReasonCode(),
				reasons.of(event.getReasonCode()), event.getOccurredAt(), event.getRecordedAt());
	}
}
