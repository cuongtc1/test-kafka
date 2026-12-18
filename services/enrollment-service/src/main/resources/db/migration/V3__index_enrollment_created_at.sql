-- SCR07 dashboard: enrollments created since a moment (the period cards and the daily chart)
CREATE INDEX ix_enrollment_created ON enrollment (created_at);
