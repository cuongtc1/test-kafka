package com.eduflow.course.reservation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/**
 * Runs a seat change again when it lost a race on the course {@code @Version}: another transaction took or released a
 * seat of the same course since it was read.
 *
 * <p>
 * The action must open its own transaction (a {@code @Transactional} service method), so each attempt reads the new
 * seat count. After {@value #ATTEMPTS} lost races the exception is thrown to the Kafka error handler, which redelivers
 * the record (1 s apart) and finally sends it to the DLT (AGENTS.md Rule 5).
 */
final class VersionRaceRetry {

	static final int ATTEMPTS = 3;

	private static final Logger log = LoggerFactory.getLogger(VersionRaceRetry.class);

	private VersionRaceRetry() {
	}

	/**
	 * @param what
	 *            what the action does, for the log, e.g. "reserving a seat in course X for enrollment Y"
	 */
	static void run(String what, Runnable action) {
		for (int attempt = 1;; attempt++) {
			try {
				action.run();
				return;
			}
			catch (ObjectOptimisticLockingFailureException e) {
				if (attempt == ATTEMPTS) {
					throw e;
				}
				log.info("Course changed while {} (attempt {}): retrying", what, attempt);
			}
		}
	}
}
