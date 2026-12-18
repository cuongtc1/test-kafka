-- Development only (spring.flyway.locations in application.yml). user-service creates its demo students with Flyway,
-- not through the app, so no UserRegistered was ever sent for them: these rows are the copies the events would have
-- produced. Same fixed ids as that seed.
INSERT INTO student_info (student_id, email, full_name, updated_at) VALUES
	('00000000-0000-7000-8000-000000000011', 'student1@eduflow.local', 'An Nguyen', now()),
	('00000000-0000-7000-8000-000000000012', 'student2@eduflow.local', 'Binh Tran', now()),
	('00000000-0000-7000-8000-000000000013', 'student3@eduflow.local', 'Chi Le', now());
