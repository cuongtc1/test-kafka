-- Names of students, for the admin screens (SCR07 latest enrollments, SCR09). A local copy of user-service's data
-- kept up to date from UserRegistered events: no call to user-service at read time (AGENTS.md Rule 4).
CREATE TABLE student_info (
	student_id UUID NOT NULL,
	email VARCHAR(254) NOT NULL,
	full_name VARCHAR(100) NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_student_info PRIMARY KEY (student_id)
);
