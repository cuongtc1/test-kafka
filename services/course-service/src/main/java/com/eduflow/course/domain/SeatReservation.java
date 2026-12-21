package com.eduflow.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * A seat held for one enrollment. Its id is the enrollment id, which comes from enrollment-service, so it is assigned,
 * not generated.
 *
 * <p>
 * {@link Persistable}: with an assigned id, Spring Data's {@code save()} cannot tell a new entity from an existing one
 * and would run a SELECT then a {@code merge()}. {@link #isNew()} tells it to {@code persist()} straight away.
 */
@Entity
@Table(name = "seat_reservation")
public class SeatReservation implements Persistable<UUID> {

	public enum Status {
		RESERVED, RELEASED,
		/** The enrollment was cancelled before any seat was reserved: no seat is held, and none may be any more. */
		CANCELLED
	}

	@Id
	@Column(name = "enrollment_id")
	private UUID enrollmentId;

	/** The course's id only, not a {@code @ManyToOne}: nothing here needs the course object. */
	@Column(name = "course_id", nullable = false, updatable = false)
	private UUID courseId;

	@Column(name = "student_id", nullable = false, updatable = false)
	private UUID studentId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Status status;

	/** {@code null} when no seat was ever held ({@link Status#CANCELLED}). */
	@Column(name = "reserved_at", updatable = false)
	private Instant reservedAt;

	@Column(name = "released_at")
	private Instant releasedAt;

	private transient boolean isNew;

	/** For Hibernate only. */
	protected SeatReservation() {
	}

	public SeatReservation(UUID enrollmentId, UUID courseId, UUID studentId, Instant reservedAt) {
		this.enrollmentId = enrollmentId;
		this.courseId = courseId;
		this.studentId = studentId;
		this.status = Status.RESERVED;
		this.reservedAt = reservedAt;
		this.isNew = true;
	}

	/** Remembers an enrollment cancelled before its seat was reserved. */
	public static SeatReservation cancelledBeforehand(UUID enrollmentId, UUID courseId, UUID studentId) {
		var reservation = new SeatReservation(enrollmentId, courseId, studentId, null);
		reservation.status = Status.CANCELLED;
		return reservation;
	}

	/**
	 * Marks the seat as given back. The row is kept, not deleted: it records that the seat was held, then released, and
	 * a second release of the same enrollment is caught here.
	 */
	public void release(Instant at) {
		if (status != Status.RESERVED) {
			throw new IllegalStateException("Seat of enrollment " + enrollmentId + " is already " + status);
		}
		status = Status.RELEASED;
		releasedAt = at;
	}

	@Override
	public UUID getId() {
		return enrollmentId;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	public UUID getCourseId() {
		return courseId;
	}

	public UUID getStudentId() {
		return studentId;
	}

	public Status getStatus() {
		return status;
	}

	public Instant getReservedAt() {
		return reservedAt;
	}

	public Instant getReleasedAt() {
		return releasedAt;
	}
}
