-- Users who can log in. The email is stored lower-case; the unique constraint makes it the login name.
CREATE TABLE app_user (
	id UUID PRIMARY KEY,
	email VARCHAR(254) NOT NULL,
	full_name VARCHAR(100) NOT NULL,
	password_hash VARCHAR(100) NOT NULL,
	role VARCHAR(20) NOT NULL,
	created_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT uk_app_user_email UNIQUE (email),
	CONSTRAINT ck_app_user_role CHECK (role IN ('ADMIN', 'STUDENT'))
);
