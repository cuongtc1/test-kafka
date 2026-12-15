package com.eduflow.course.domain;

import com.eduflow.common.error.BusinessException;
import com.eduflow.course.CourseMessageKey;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * A course students can enroll in. New courses start as {@link CourseStatus#DRAFT} with no seat reserved.
 *
 * <p>
 * {@link AuditingEntityListener} fills {@link #createdAt} before the INSERT and {@link #updatedAt} before every INSERT
 * and UPDATE (enabled by {@code JpaAuditingConfiguration}), so no code has to remember to set them.
 */
@Entity
@Table(name = "course")
@EntityListeners(AuditingEntityListener.class)
public class Course {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	/**
	 * Many courses share one topic: the {@code topic_id} column holds the foreign key, and Hibernate turns it into a
	 * {@link Topic} object. JPA loads a {@code @ManyToOne} EAGERly by default (one extra join or query every time a
	 * course is read); LAZY loads it only when a getter of the topic is called, inside a transaction.
	 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_id", nullable = false)
	private Topic topic;

	@Column(nullable = false, length = 120)
	private String title;

	@Column(nullable = false, length = 2000)
	private String description;

	@Column(nullable = false, length = 100)
	private String instructor;

	/** In VND, whole numbers. {@code BigDecimal}, never {@code double}: money must not suffer rounding errors. */
	@Column(nullable = false, precision = 12, scale = 0)
	private BigDecimal price;

	@Column(name = "total_seats", nullable = false)
	private int totalSeats;

	@Column(name = "reserved_seats", nullable = false)
	private int reservedSeats;

	@Column(name = "starts_on", nullable = false)
	private LocalDate startsOn;

	@Column(name = "ends_on", nullable = false)
	private LocalDate endsOn;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private CourseStatus status;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/**
	 * Optimistic locking. Hibernate adds it to every UPDATE: {@code ... SET version = 8 WHERE id = ? AND version = 7}.
	 * If another transaction changed the course since it was read, no row matches and Hibernate throws an
	 * {@code OptimisticLockException} instead of silently overwriting that change (a "lost update", e.g. two students
	 * both taking the last seat). No lock is held while reading: conflicts are detected, not prevented.
	 */
	@Version
	private long version;

	/** For Hibernate only. */
	protected Course() {
	}

	public Course(Topic topic, String title, String description, String instructor, BigDecimal price, int totalSeats,
			LocalDate startsOn, LocalDate endsOn) {
		this.reservedSeats = 0;
		this.status = CourseStatus.DRAFT;
		update(topic, title, description, instructor, price, totalSeats, startsOn, endsOn);
	}

	/**
	 * Changes the details, in any status. There is no {@code save()} after this: the entity is managed, so Hibernate
	 * compares it with the snapshot taken when it was loaded and writes an UPDATE at the next flush (dirty checking).
	 */
	public void update(Topic topic, String title, String description, String instructor, BigDecimal price,
			int totalSeats, LocalDate startsOn, LocalDate endsOn) {
		if (endsOn.isBefore(startsOn)) {
			throw BusinessException.badRequest(CourseMessageKey.ADMIN_ENDS_BEFORE_STARTS);
		}
		if (totalSeats < reservedSeats) {
			throw BusinessException.businessRule(CourseMessageKey.ADMIN_SEATS_BELOW_RESERVED, reservedSeats);
		}
		this.topic = topic;
		this.title = title.trim();
		this.description = description.trim();
		this.instructor = instructor.trim();
		this.price = price;
		this.totalSeats = totalSeats;
		this.startsOn = startsOn;
		this.endsOn = endsOn;
	}

	/** Puts a draft or unpublished course in the catalog. */
	public void publish() {
		if (status == CourseStatus.PUBLISHED) {
			throw BusinessException.conflict(CourseMessageKey.ADMIN_ALREADY_PUBLISHED);
		}
		status = CourseStatus.PUBLISHED;
	}

	/** Hides a published course. Existing enrollments are not touched. */
	public void unpublish() {
		if (status != CourseStatus.PUBLISHED) {
			throw BusinessException.conflict(CourseMessageKey.ADMIN_NOT_PUBLISHED);
		}
		status = CourseStatus.UNPUBLISHED;
	}

	/** Only published courses take enrollments. */
	public boolean isOpenForEnrollment() {
		return status == CourseStatus.PUBLISHED;
	}

	/**
	 * Takes one seat for an enrollment. The caller checks {@link #getSeatsLeft()} first and rejects the enrollment when
	 * it is 0; reaching here without a seat is a programming error.
	 */
	public void reserveSeat() {
		if (getSeatsLeft() <= 0) {
			throw new IllegalStateException("No seat left in course " + id);
		}
		reservedSeats++;
	}

	/**
	 * Gives back a seat taken by {@link #reserveSeat()}: the compensation of the saga when the payment fails. Works in
	 * any status: a course unpublished meanwhile still gets its seat back.
	 */
	public void releaseSeat() {
		if (reservedSeats <= 0) {
			throw new IllegalStateException("No reserved seat to release in course " + id);
		}
		reservedSeats--;
	}

	public int getSeatsLeft() {
		return totalSeats - reservedSeats;
	}

	public UUID getId() {
		return id;
	}

	public Topic getTopic() {
		return topic;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public String getInstructor() {
		return instructor;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public int getTotalSeats() {
		return totalSeats;
	}

	public int getReservedSeats() {
		return reservedSeats;
	}

	public LocalDate getStartsOn() {
		return startsOn;
	}

	public LocalDate getEndsOn() {
		return endsOn;
	}

	public CourseStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
