-- Local copies of what other services own, kept up to date from their events (event-carried state transfer).
-- notification-service never calls user-service or course-service: the events already carry the data it needs to
-- write an email (who, to which address, about which course), so it stores them as they arrive.

-- From UserRegistered (user-service)
CREATE TABLE user_contact (
	user_id UUID NOT NULL,
	email VARCHAR(254) NOT NULL,
	full_name VARCHAR(100) NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_user_contact PRIMARY KEY (user_id)
);

-- From CoursePublished and CourseUpdated (course-service): only what an email mentions
CREATE TABLE course_info (
	course_id UUID NOT NULL,
	title VARCHAR(120) NOT NULL,
	updated_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_course_info PRIMARY KEY (course_id)
);
