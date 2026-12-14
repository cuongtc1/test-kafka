-- Optimistic locking: every UPDATE of a course checks and bumps this number (Course.version, @Version).
-- Two transactions that read the same version cannot both write: the second UPDATE matches no row.
ALTER TABLE course ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- One row per seat the saga reserved for an enrollment (enrollment-service owns the enrollment itself).
-- Releasing a seat (payment failed, step 5.4) only touches a RESERVED row, so a seat is never released twice.
CREATE TABLE seat_reservation (
	enrollment_id UUID NOT NULL,
	course_id UUID NOT NULL,
	student_id UUID NOT NULL,
	status VARCHAR(20) NOT NULL,
	reserved_at TIMESTAMPTZ NOT NULL,
	released_at TIMESTAMPTZ,
	CONSTRAINT pk_seat_reservation PRIMARY KEY (enrollment_id),
	CONSTRAINT fk_seat_reservation_course FOREIGN KEY (course_id) REFERENCES course (id),
	CONSTRAINT ck_seat_reservation_status CHECK (status IN ('RESERVED', 'RELEASED'))
);

CREATE INDEX ix_seat_reservation_course ON seat_reservation (course_id);
