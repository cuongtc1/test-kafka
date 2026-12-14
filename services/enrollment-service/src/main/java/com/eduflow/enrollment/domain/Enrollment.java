package com.eduflow.enrollment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * A student's request to join a course. It starts {@link EnrollmentStatus#PENDING}; the saga (steps 5.2 to 5.4)
 * confirms or cancels it.
 *
 * <p>
 * The course and the student live in other services: only their ids are kept here, never a {@code @ManyToOne} to a
 * table this service does not own.
 */
@Entity
@Table(name = "enrollment")
@EntityListeners(AuditingEntityListener.class)
public class Enrollment {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(name = "course_id", nullable = false, updatable = false)
	private UUID courseId;

	@Column(name = "student_id", nullable = false, updatable = false)
	private UUID studentId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private EnrollmentStatus status;

	@Column(name = "reason_code", length = 100)
	private String reasonCode;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** For Hibernate only. */
	protected Enrollment() {
	}

	private Enrollment(UUID courseId, UUID studentId) {
		this.courseId = courseId;
		this.studentId = studentId;
		this.status = EnrollmentStatus.PENDING;
	}

	/** A new request, waiting for the saga. Its id is generated when it is saved. */
	public static Enrollment request(UUID courseId, UUID studentId) {
		return new Enrollment(courseId, studentId);
	}

	public UUID getId() {
		return id;
	}

	public UUID getCourseId() {
		return courseId;
	}

	public UUID getStudentId() {
		return studentId;
	}

	public EnrollmentStatus getStatus() {
		return status;
	}

	public String getReasonCode() {
		return reasonCode;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
