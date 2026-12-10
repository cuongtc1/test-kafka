-- Demo data for local development only (Flyway location db/seed). Fixed ids so other services and docs can refer to them.
-- No enrollments exist yet, so every course starts with reserved_seats = 0.
INSERT INTO topic (id, name) VALUES
	('00000000-0000-7000-8000-000000000101', 'Programming'),
	('00000000-0000-7000-8000-000000000102', 'Data'),
	('00000000-0000-7000-8000-000000000103', 'Design'),
	('00000000-0000-7000-8000-000000000104', 'Business');

INSERT INTO course (id, topic_id, title, description, instructor, price, total_seats, starts_on, ends_on, status,
		created_at, updated_at) VALUES
	('00000000-0000-7000-8000-000000000201', '00000000-0000-7000-8000-000000000101', 'Java Fundamentals',
		'Variables, classes, collections and streams: a first solid step into Java.', 'Minh Pham',
		1500000, 30, '2027-01-11', '2027-03-01', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	('00000000-0000-7000-8000-000000000202', '00000000-0000-7000-8000-000000000101', 'Spring Boot in Practice',
		'Build and test a REST API with Spring Boot, JPA and Flyway.', 'Lan Hoang',
		2500000, 25, '2027-01-18', '2027-03-15', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	-- Only 3 seats: easy to sell out when trying the enrollment saga
	('00000000-0000-7000-8000-000000000203', '00000000-0000-7000-8000-000000000101', 'Apache Kafka for Developers',
		'Producers, consumers, partitions and sagas, with hands-on labs.', 'Tuan Do',
		3000000, 3, '2027-02-01', '2027-03-29', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	('00000000-0000-7000-8000-000000000204', '00000000-0000-7000-8000-000000000102', 'SQL and PostgreSQL',
		'Queries, joins, indexes and transactions on a real database.', 'Huong Vu',
		1800000, 40, '2027-01-12', '2027-02-23', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	('00000000-0000-7000-8000-000000000205', '00000000-0000-7000-8000-000000000102', 'Data Analysis with Python',
		'Clean, explore and chart data with pandas.', 'Quang Bui',
		2200000, 20, '2027-02-08', '2027-04-05', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	-- A single seat: two students racing for it shows optimistic locking (plan step 5.2)
	('00000000-0000-7000-8000-000000000206', '00000000-0000-7000-8000-000000000103', 'UI Design Basics',
		'Layout, color and typography for clear interfaces.', 'Mai Dang',
		1200000, 1, '2027-01-20', '2027-02-17', 'PUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	('00000000-0000-7000-8000-000000000207', '00000000-0000-7000-8000-000000000104', 'Product Management 101',
		'From an idea to a roadmap: discovery, priorities and metrics.', 'Son Ngo',
		2000000, 15, '2027-03-01', '2027-04-12', 'DRAFT', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z'),
	('00000000-0000-7000-8000-000000000208', '00000000-0000-7000-8000-000000000104', 'Spreadsheet Tricks',
		'Formulas and pivot tables for everyday reports.', 'Thao Ly',
		900000, 10, '2027-01-05', '2027-01-26', 'UNPUBLISHED', '2026-12-01T08:00:00Z', '2026-12-01T08:00:00Z');
