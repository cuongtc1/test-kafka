package com.eduflow.enrollment.domain;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.event.EnrollmentCancelled;
import com.eduflow.contracts.event.EventType;
import com.eduflow.contracts.event.PaymentFailed;
import com.eduflow.contracts.event.SeatRejected;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

/**
 * One step in the timeline of an {@link Enrollment}: a saga event that concerns it. Created only through
 * {@link Enrollment#record}, saved with its enrollment (cascade), never on its own: there is no repository for it.
 */
@Entity
@Table(name = "enrollment_event")
public class EnrollmentEvent {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	/**
	 * The owning side of the relationship: this column holds the foreign key. LAZY because the default of
	 * {@code @ManyToOne} is EAGER, which would load the enrollment again with every event.
	 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "enrollment_id", nullable = false, updatable = false)
	private Enrollment enrollment;

	@Column(name = "event_id", updatable = false)
	private UUID eventId;

	@Enumerated(EnumType.STRING)
	@Column(name = "event_type", nullable = false, updatable = false, length = 40)
	private EventType type;

	@Column(name = "reason_code", updatable = false, length = 100)
	private String reasonCode;

	@Column(name = "occurred_at", nullable = false, updatable = false)
	private Instant occurredAt;

	/** Set by Hibernate when the row is inserted, not when the event is added in memory. */
	@CreationTimestamp
	@Column(name = "recorded_at", nullable = false, updatable = false)
	private Instant recordedAt;

	/** For Hibernate only. */
	protected EnrollmentEvent() {
	}

	EnrollmentEvent(Enrollment enrollment, EventEnvelope<?> event) {
		this.enrollment = enrollment;
		this.eventId = event.eventId();
		this.type = EventType.of(event.payload());
		this.reasonCode = reasonCode(event);
		this.occurredAt = event.occurredAt();
	}

	private static String reasonCode(EventEnvelope<?> event) {
		return switch (event.payload()) {
			case SeatRejected rejected -> rejected.reasonCode();
			case PaymentFailed failed -> failed.reasonCode();
			case EnrollmentCancelled cancelled -> cancelled.reasonCode();
			default -> null;
		};
	}

	public UUID getId() {
		return id;
	}

	public Enrollment getEnrollment() {
		return enrollment;
	}

	/** {@code null} for the steps rebuilt from enrollments older than the timeline. */
	public UUID getEventId() {
		return eventId;
	}

	public EventType getType() {
		return type;
	}

	public String getReasonCode() {
		return reasonCode;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}
}
