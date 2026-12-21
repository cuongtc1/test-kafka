-- An enrollment may be cancelled before its seat was ever reserved, while its EnrollmentRequested waits in the DLT.
-- A CANCELLED row (no seat held, so no reserved_at) remembers it: a request replayed later must not take a seat.
ALTER TABLE seat_reservation ALTER COLUMN reserved_at DROP NOT NULL;
ALTER TABLE seat_reservation DROP CONSTRAINT ck_seat_reservation_status;
ALTER TABLE seat_reservation ADD CONSTRAINT ck_seat_reservation_status
	CHECK (status IN ('RESERVED', 'RELEASED', 'CANCELLED'));
ALTER TABLE seat_reservation ADD CONSTRAINT ck_seat_reservation_reserved_at
	CHECK (status = 'CANCELLED' OR reserved_at IS NOT NULL);
