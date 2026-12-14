-- One simulated charge per enrollment. course_id and student_id point into other services: plain UUIDs, no foreign keys.
CREATE TABLE payment (
	id UUID NOT NULL,
	enrollment_id UUID NOT NULL,
	course_id UUID NOT NULL,
	student_id UUID NOT NULL,
	amount NUMERIC(12, 0) NOT NULL,
	status VARCHAR(20) NOT NULL,
	-- Why the gateway declined it: a message key (saga.error.*), set with status FAILED
	reason_code VARCHAR(100),
	created_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_payment PRIMARY KEY (id),
	-- An enrollment is charged at most once, even if SeatReserved is delivered twice
	CONSTRAINT uq_payment_enrollment UNIQUE (enrollment_id),
	CONSTRAINT ck_payment_status CHECK (status IN ('COMPLETED', 'FAILED')),
	CONSTRAINT ck_payment_amount CHECK (amount >= 0)
);

-- The settings of the simulated gateway: always exactly one row (id = 1).
-- Kept in the database, not in application.yml, so an admin can change it at runtime (SCR10) and it survives a restart.
CREATE TABLE payment_setting (
	id SMALLINT NOT NULL,
	-- Share of payments declined, from 0.00 (none) to 1.00 (all)
	failure_rate NUMERIC(3, 2) NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_payment_setting PRIMARY KEY (id),
	CONSTRAINT ck_payment_setting_single_row CHECK (id = 1),
	CONSTRAINT ck_payment_setting_failure_rate CHECK (failure_rate BETWEEN 0 AND 1)
);

INSERT INTO payment_setting (id, failure_rate, updated_at) VALUES (1, 0.20, now());
