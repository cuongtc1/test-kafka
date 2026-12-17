package com.eduflow.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Where to write to a user: a local copy of user-service's data, from {@code UserRegistered}. The id is user-service's,
 * assigned, not generated.
 *
 * <p>
 * {@link Persistable}: with an assigned id, Spring Data's {@code save()} cannot tell a new entity from an existing one
 * and would run a SELECT then a {@code merge()}. {@link #isNew()} tells it to {@code persist()} straight away.
 */
@Entity
@Table(name = "user_contact")
public class UserContact implements Persistable<UUID> {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Column(nullable = false, length = 254)
	private String email;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private transient boolean isNew;

	/** For Hibernate only. */
	protected UserContact() {
	}

	public UserContact(UUID userId, String email, String fullName, Instant at) {
		this.userId = userId;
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
		return userId;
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
