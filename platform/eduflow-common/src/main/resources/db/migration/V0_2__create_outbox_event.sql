-- Shipped in eduflow-common, like V0_1. The Transactional Outbox: an event to publish is first saved here, in the same
-- transaction as the business change, then OutboxRelay sends it to Kafka and sets published_at.
-- Services whose database already ran V1 apply this one out of order (spring.flyway.out-of-order: true).
CREATE TABLE outbox_event (
	-- Publishing order: the relay sends pending rows by ascending id
	id BIGINT GENERATED ALWAYS AS IDENTITY,
	event_id UUID NOT NULL,
	event_type VARCHAR(100) NOT NULL,
	topic VARCHAR(200) NOT NULL,
	message_key VARCHAR(200) NOT NULL,
	-- The whole EventEnvelope, sent as the Kafka message value. JSONB so it can be queried in psql.
	envelope JSONB NOT NULL,
	created_at TIMESTAMPTZ NOT NULL,
	-- NULL until Kafka acknowledged the message; published rows are deleted after a retention period
	published_at TIMESTAMPTZ,
	attempts INTEGER NOT NULL DEFAULT 0,
	last_error VARCHAR(1000),
	CONSTRAINT pk_outbox_event PRIMARY KEY (id),
	CONSTRAINT uq_outbox_event_event_id UNIQUE (event_id)
);

-- The relay's query: the few pending rows, in id order
CREATE INDEX ix_outbox_event_pending ON outbox_event (id) WHERE published_at IS NULL;
-- The clean-up's query: published rows older than the retention period
CREATE INDEX ix_outbox_event_published_at ON outbox_event (published_at) WHERE published_at IS NOT NULL;
