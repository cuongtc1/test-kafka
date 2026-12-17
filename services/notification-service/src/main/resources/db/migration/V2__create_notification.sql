-- In-app notifications (SCR06 and the header bell). The text is not stored: type + args are rendered with
-- messages.properties when the list is read, so a reworded message also applies to old notifications.
CREATE TABLE notification (
	id UUID NOT NULL,
	user_id UUID NOT NULL,
	-- WELCOME, ENROLLMENT_CONFIRMED, ENROLLMENT_CANCELLED: chooses the title and body message keys
	type VARCHAR(40) NOT NULL,
	-- The values of {0}, {1}... of the body, e.g. ["Kafka Streams"]: a JSON array of strings
	args JSONB NOT NULL,
	-- The course it is about, if any: the frontend links to its page
	course_id UUID,
	-- Why an enrollment was cancelled (a saga.error.* key), rendered as text with the rest
	reason_code VARCHAR(100),
	created_at TIMESTAMPTZ NOT NULL,
	read_at TIMESTAMPTZ,
	CONSTRAINT pk_notification PRIMARY KEY (id),
	CONSTRAINT ck_notification_type CHECK (type IN ('WELCOME', 'ENROLLMENT_CONFIRMED', 'ENROLLMENT_CANCELLED'))
);

-- SCR06: a user's notifications, newest first
CREATE INDEX ix_notification_user ON notification (user_id, created_at DESC);

-- The bell: unread notifications of a user. A partial index only holds the unread rows, so it stays small.
CREATE INDEX ix_notification_unread ON notification (user_id) WHERE read_at IS NULL;
