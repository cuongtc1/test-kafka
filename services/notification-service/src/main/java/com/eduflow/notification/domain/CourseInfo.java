package com.eduflow.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * What an email says about a course: a local copy of course-service's data, from {@code CoursePublished} and
 * {@code CourseUpdated}. The id is course-service's, assigned, not generated ({@link Persistable}: see
 * {@link UserContact}).
 */
@Entity
@Table(name = "course_info")
public class CourseInfo implements Persistable<UUID> {

	@Id
	@Column(name = "course_id")
	private UUID courseId;

	@Column(nullable = false, length = 120)
	private String title;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private transient boolean isNew;

	/** For Hibernate only. */
	protected CourseInfo() {
	}

	public CourseInfo(UUID courseId, String title, Instant at) {
		this.courseId = courseId;
		this.title = title;
		this.updatedAt = at;
		this.isNew = true;
	}

	/** A later event carries the full new state: the title simply replaces the old one (dirty checking saves it). */
	public void update(String title, Instant at) {
		this.title = title;
		this.updatedAt = at;
	}

	@Override
	public UUID getId() {
		return courseId;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	public String getTitle() {
		return title;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
