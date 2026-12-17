-- Dead-letter messages an admin sent back to their original topic from SCR10. A DLT record cannot be changed or
-- deleted (a Kafka log is append-only), so this table is what remembers that it was replayed, and prevents a
-- second replay by accident.
CREATE TABLE dlt_replay (
	topic VARCHAR(200) NOT NULL,
	partition_no INTEGER NOT NULL,
	record_offset BIGINT NOT NULL,
	replayed_at TIMESTAMPTZ NOT NULL,
	-- The admin who replayed it
	replayed_by UUID NOT NULL,
	CONSTRAINT pk_dlt_replay PRIMARY KEY (topic, partition_no, record_offset)
);
