-- The timeline of an enrollment (SCR09): one row per saga event that concerns it, the ones this service publishes
-- (EnrollmentRequested, EnrollmentConfirmed, EnrollmentCancelled) and the ones it consumes (SeatReserved, SeatRejected,
-- PaymentCompleted, PaymentFailed). A child of enrollment, in the same database: a real foreign key this time.
CREATE TABLE enrollment_event (
	id UUID NOT NULL,
	enrollment_id UUID NOT NULL,
	-- The Kafka event id; NULL for the rows rebuilt below from enrollments older than this table
	event_id UUID,
	-- EventType constant name, e.g. SEAT_RESERVED
	event_type VARCHAR(40) NOT NULL,
	-- Why it failed: a message key (saga.error.*), for SeatRejected, PaymentFailed and EnrollmentCancelled
	reason_code VARCHAR(100),
	-- When the publishing service created the event (envelope occurredAt)
	occurred_at TIMESTAMPTZ NOT NULL,
	-- When this service saved it: the gap shows how long the event spent on its way
	recorded_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_enrollment_event PRIMARY KEY (id),
	CONSTRAINT fk_enrollment_event_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollment (id)
);

-- One enrollment's timeline, in order: also serves the foreign key (PostgreSQL does not index it by itself)
CREATE INDEX ix_enrollment_event_enrollment ON enrollment_event (enrollment_id, occurred_at);

-- An event is recorded once, even if the same record is consumed twice
CREATE UNIQUE INDEX uq_enrollment_event_event ON enrollment_event (event_id) WHERE event_id IS NOT NULL;

-- Backfill: the enrollments that exist already get what their row still tells, the request and the outcome.
-- The seat and payment answers in between were never stored, so they cannot be rebuilt.
INSERT INTO enrollment_event (id, enrollment_id, event_type, occurred_at, recorded_at)
SELECT gen_random_uuid(), id, 'ENROLLMENT_REQUESTED', created_at, created_at
FROM enrollment;

INSERT INTO enrollment_event (id, enrollment_id, event_type, reason_code, occurred_at, recorded_at)
SELECT gen_random_uuid(), id,
	CASE status WHEN 'CONFIRMED' THEN 'ENROLLMENT_CONFIRMED' ELSE 'ENROLLMENT_CANCELLED' END,
	reason_code, updated_at, updated_at
FROM enrollment
WHERE status IN ('CONFIRMED', 'CANCELLED');
