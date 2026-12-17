-- Development only (spring.flyway.locations in application.yml). user-service and course-service create their demo
-- data with Flyway, not through the app, so no UserRegistered or CoursePublished was ever sent for it: these rows are
-- the copies the events would have produced. Same fixed ids as those seeds.
INSERT INTO user_contact (user_id, email, full_name, updated_at) VALUES
	('00000000-0000-7000-8000-000000000001', 'admin@eduflow.local', 'Ada Admin', now()),
	('00000000-0000-7000-8000-000000000011', 'student1@eduflow.local', 'An Nguyen', now()),
	('00000000-0000-7000-8000-000000000012', 'student2@eduflow.local', 'Binh Tran', now()),
	('00000000-0000-7000-8000-000000000013', 'student3@eduflow.local', 'Chi Le', now());

INSERT INTO course_info (course_id, title, updated_at) VALUES
	('00000000-0000-7000-8000-000000000201', 'Java Fundamentals', now()),
	('00000000-0000-7000-8000-000000000202', 'Spring Boot in Practice', now()),
	('00000000-0000-7000-8000-000000000203', 'Apache Kafka for Developers', now()),
	('00000000-0000-7000-8000-000000000204', 'SQL and PostgreSQL', now()),
	('00000000-0000-7000-8000-000000000205', 'Data Analysis with Python', now()),
	('00000000-0000-7000-8000-000000000206', 'UI Design Basics', now()),
	('00000000-0000-7000-8000-000000000207', 'Product Management 101', now()),
	('00000000-0000-7000-8000-000000000208', 'Spreadsheet Tricks', now());
