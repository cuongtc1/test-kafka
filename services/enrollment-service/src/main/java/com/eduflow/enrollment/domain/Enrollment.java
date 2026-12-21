package com.eduflow.enrollment.domain;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.enrollment.EnrollmentMessageKey;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

	/**
	 * The timeline, oldest first. {@code mappedBy}: the foreign key belongs to {@link EnrollmentEvent#getEnrollment},
	 * this side only mirrors it. LAZY (the default of {@code @OneToMany}): loading an enrollment does not load its
	 * events; they are read on first access, which needs an open session (a transaction here, open-in-view is off).
	 * {@code cascade = ALL}: an event added to the list is inserted with the enrollment, no repository needed.
	 * {@code orphanRemoval}: an event taken out of the list would be deleted (never done: the timeline only grows).
	 */
	@OneToMany(mappedBy = "enrollment", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("occurredAt ASC, id ASC") // id: UUID v7, in insertion order, for two events of the same microsecond
	private List<EnrollmentEvent> events = new ArrayList<>();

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

	/** End of the saga, success: the seat is held and paid for. */
	public void confirm() {
		requirePending("confirm");
		status = EnrollmentStatus.CONFIRMED;
	}

	/**
	 * End of the saga, failure. The partial unique index no longer counts this row, so the student may try again.
	 *
	 * @param reasonCode
	 *            the message key of the reason, copied from the event that caused it (saga.error.*)
	 */
	public void cancel(String reasonCode) {
		requirePending("cancel");
		status = EnrollmentStatus.CANCELLED;
		this.reasonCode = reasonCode;
	}

	/** An admin ends a saga that is still running (SCR09). Its answers may still arrive: {@link #isCancelledByAdmin}. */
	public void cancelByAdmin() {
		cancel(EnrollmentMessageKey.SAGA_CANCELLED_BY_ADMIN.code());
	}

	/**
	 * The one case where an answer after the end is expected: the other services did not know about the cancellation
	 * when they answered.
	 */
	public boolean isCancelledByAdmin() {
		return EnrollmentMessageKey.SAGA_CANCELLED_BY_ADMIN.code().equals(reasonCode);
	}

	/**
	 * Adds a saga event to the timeline, whatever the status: an answer may also arrive after the outcome it caused
	 * was recorded (the course and payment topics are read by separate listeners).
	 */
	public void record(EventEnvelope<?> event) {
		events.add(new EnrollmentEvent(this, event));
	}

	/** The saga ends once: a second outcome for one enrollment means a bug upstream, never a case to hide. */
	private void requirePending(String action) {
		if (status != EnrollmentStatus.PENDING) {
			throw new IllegalStateException("Cannot " + action + " enrollment " + id + ": it is already " + status);
		}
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

	/** Read-only view: events are added through {@link #record} only. */
	public List<EnrollmentEvent> getEvents() {
		return Collections.unmodifiableList(events);
	}
}
