package com.eduflow.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** The result of one simulated charge for a reserved seat. Written once, never changed. */
@Entity
@Table(name = "payment")
public class Payment {

	public enum Status {
		COMPLETED, FAILED
	}

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(name = "enrollment_id", nullable = false, updatable = false)
	private UUID enrollmentId;

	@Column(name = "course_id", nullable = false, updatable = false)
	private UUID courseId;

	@Column(name = "student_id", nullable = false, updatable = false)
	private UUID studentId;

	/** In VND, whole numbers. */
	@Column(nullable = false, precision = 12, scale = 0, updatable = false)
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private Status status;

	@Column(name = "reason_code", length = 100, updatable = false)
	private String reasonCode;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	/** For Hibernate only. */
	protected Payment() {
	}

	private Payment(UUID enrollmentId, UUID courseId, UUID studentId, BigDecimal amount, Status status,
			String reasonCode, Instant createdAt) {
		this.enrollmentId = enrollmentId;
		this.courseId = courseId;
		this.studentId = studentId;
		this.amount = amount;
		this.status = status;
		this.reasonCode = reasonCode;
		this.createdAt = createdAt;
	}

	public static Payment completed(UUID enrollmentId, UUID courseId, UUID studentId, BigDecimal amount,
			Instant at) {
		return new Payment(enrollmentId, courseId, studentId, amount, Status.COMPLETED, null, at);
	}

	public static Payment failed(UUID enrollmentId, UUID courseId, UUID studentId, BigDecimal amount,
			String reasonCode, Instant at) {
		return new Payment(enrollmentId, courseId, studentId, amount, Status.FAILED, reasonCode, at);
	}

	public UUID getId() {
		return id;
	}

	public UUID getEnrollmentId() {
		return enrollmentId;
	}

	public UUID getCourseId() {
		return courseId;
	}

	public UUID getStudentId() {
		return studentId;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public Status getStatus() {
		return status;
	}

	public String getReasonCode() {
		return reasonCode;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
