package com.eduflow.enrollment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * A student's name and email: a local copy of user-service's data, from {@code UserRegistered}. The id is
 * user-service's, assigned, not generated ({@link Persistable}: {@code save()} persists without a SELECT first).
 */
@Entity
@Table(name = "student_info")
public class StudentInfo implements Persistable<UUID> {

	@Id
	@Column(name = "student_id")
	private UUID studentId;

	@Column(nullable = false, length = 254)
	private String email;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private transient boolean isNew;

	/** For Hibernate only. */
	protected StudentInfo() {
	}

	public StudentInfo(UUID studentId, String email, String fullName, Instant at) {
		this.studentId = studentId;
		this.email = email;
		this.fullName = fullName;
		this.updatedAt = at;
		this.isNew = true;
	}

	/** Replaces the copy with newer data from user-service. */
	public void update(String email, String fullName, Instant at) {
		this.email = email;
		this.fullName = fullName;
		this.updatedAt = at;
	}

	@Override
	public UUID getId() {
		return studentId;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	public String getEmail() {
		return email;
	}

	public String getFullName() {
		return fullName;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
