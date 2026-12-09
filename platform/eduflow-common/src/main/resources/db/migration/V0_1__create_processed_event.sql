-- Shipped in eduflow-common: Flyway finds it in every service and runs it before the service's own V1.
-- One row per (event, consumer) already handled. The primary key is the idempotency guard: a duplicate
-- delivery of the same event to the same consumer cannot insert a second row.
CREATE TABLE processed_event (
	event_id UUID NOT NULL,
	consumer VARCHAR(100) NOT NULL,
	processed_at TIMESTAMPTZ NOT NULL,
	CONSTRAINT pk_processed_event PRIMARY KEY (event_id, consumer)
);
