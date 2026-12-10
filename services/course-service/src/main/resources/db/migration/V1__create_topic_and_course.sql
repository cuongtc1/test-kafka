-- Subjects used to group and filter the catalog (SCR03). Reference data: few rows, rarely changed.
CREATE TABLE topic (
	id UUID PRIMARY KEY,
	name VARCHAR(60) NOT NULL,
	CONSTRAINT uk_topic_name UNIQUE (name)
);

-- A course students can enroll in. Seats left = total_seats - reserved_seats; the saga reserves and releases seats.
CREATE TABLE course (
	id UUID PRIMARY KEY,
	topic_id UUID NOT NULL,
	title VARCHAR(120) NOT NULL,
	description VARCHAR(2000) NOT NULL,
	instructor VARCHAR(100) NOT NULL,
	price NUMERIC(12, 0) NOT NULL, -- VND, whole numbers
	total_seats INTEGER NOT NULL,
	reserved_seats INTEGER NOT NULL DEFAULT 0,
	starts_on DATE NOT NULL,
	ends_on DATE NOT NULL,
	status VARCHAR(20) NOT NULL,
	created_at TIMESTAMPTZ NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT fk_course_topic FOREIGN KEY (topic_id) REFERENCES topic (id),
	CONSTRAINT ck_course_price CHECK (price >= 0),
	CONSTRAINT ck_course_seats CHECK (total_seats > 0 AND reserved_seats BETWEEN 0 AND total_seats),
	CONSTRAINT ck_course_dates CHECK (ends_on >= starts_on),
	CONSTRAINT ck_course_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'UNPUBLISHED'))
);

-- PostgreSQL does not index a foreign key by itself, and the catalog filters by topic
CREATE INDEX ix_course_topic ON course (topic_id);
