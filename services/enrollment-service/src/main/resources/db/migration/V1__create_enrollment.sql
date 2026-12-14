-- A student's request to join a course, and where it stands in the saga.
-- course_id and student_id point into other services' databases: plain UUIDs, no foreign keys (AGENTS.md Rule 4).
CREATE TABLE enrollment (
	id UUID NOT NULL,
	course_id UUID NOT NULL,
	student_id UUID NOT NULL,
	status VARCHAR(20) NOT NULL,
	-- Why the saga cancelled it: a message key (saga.error.*), set with status CANCELLED
	reason_code VARCHAR(100),
	created_at TIMESTAMPTZ NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_enrollment PRIMARY KEY (id),
	CONSTRAINT ck_enrollment_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED'))
);

-- One active enrollment per student and course; a cancelled one does not count, so the student may try again.
-- A partial unique index: the rule holds even when two requests race past the service's own check.
CREATE UNIQUE INDEX uq_enrollment_active ON enrollment (student_id, course_id)
	WHERE status IN ('PENDING', 'CONFIRMED');

-- "My courses" (SCR05), newest first
CREATE INDEX ix_enrollment_student ON enrollment (student_id, created_at DESC);
