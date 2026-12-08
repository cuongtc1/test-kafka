-- Runs once, on the first start of an empty PostgreSQL volume.
-- One database per service: a service never reads another service's database (AGENTS.md Rule 4).
CREATE DATABASE user_db;
CREATE DATABASE course_db;
CREATE DATABASE enrollment_db;
CREATE DATABASE payment_db;
CREATE DATABASE notification_db;
