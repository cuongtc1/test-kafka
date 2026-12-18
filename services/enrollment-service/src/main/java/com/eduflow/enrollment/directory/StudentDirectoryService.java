package com.eduflow.enrollment.directory;

import com.eduflow.common.idempotency.ProcessedEventGuard;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.enrollment.domain.StudentInfo;
import com.eduflow.enrollment.domain.StudentInfoRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the local copy of student names (event-carried state transfer): the event carries the data, so the admin
 * screens never have to ask user-service, and keep working while it is down.
 */
@Service
public class StudentDirectoryService {

	/** The idempotency name of this step in {@code processed_event}. */
	static final String CONSUMER = "enrollment-student-info";

	private final StudentInfoRepository students;
	private final ProcessedEventGuard guard;
	private final Clock clock;

	public StudentDirectoryService(StudentInfoRepository students, ProcessedEventGuard guard, Clock clock) {
		this.students = students;
		this.guard = guard;
		this.clock = clock;
	}

	@Transactional
	public void save(UUID eventId, UserRegistered user) {
		if (!guard.markProcessed(eventId, CONSUMER)) {
			return;
		}
		students.findById(user.userId()).ifPresentOrElse(
				student -> student.update(user.email(), user.fullName(), clock.instant()),
				() -> students.save(new StudentInfo(user.userId(), user.email(), user.fullName(), clock.instant())));
	}
}
