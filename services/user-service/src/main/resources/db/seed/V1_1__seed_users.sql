-- Demo accounts for local development only: this folder is added to spring.flyway.locations in application.yml,
-- never in a real environment. Every password is "Passw0rd!" (BCrypt hash below).
-- Fixed ids so other services can refer to these users in their own seed data.
INSERT INTO app_user (id, email, full_name, password_hash, role, created_at) VALUES
	('00000000-0000-7000-8000-000000000001', 'admin@eduflow.local', 'Ada Admin',
		'$2a$10$gLknrPU7FQ.aQQ3/r9RToe46ap4h9XGJhCwJwQdt4xNe/l7x36Nqq', 'ADMIN', now()),
	('00000000-0000-7000-8000-000000000011', 'student1@eduflow.local', 'An Nguyen',
		'$2a$10$gLknrPU7FQ.aQQ3/r9RToe46ap4h9XGJhCwJwQdt4xNe/l7x36Nqq', 'STUDENT', now()),
	('00000000-0000-7000-8000-000000000012', 'student2@eduflow.local', 'Binh Tran',
		'$2a$10$gLknrPU7FQ.aQQ3/r9RToe46ap4h9XGJhCwJwQdt4xNe/l7x36Nqq', 'STUDENT', now()),
	('00000000-0000-7000-8000-000000000013', 'student3@eduflow.local', 'Chi Le',
		'$2a$10$gLknrPU7FQ.aQQ3/r9RToe46ap4h9XGJhCwJwQdt4xNe/l7x36Nqq', 'STUDENT', now());
