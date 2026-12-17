package com.eduflow.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.eduflow.notification.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * What the {@code @Modifying} bulk UPDATE does to the persistence context, inside one transaction (the situation where
 * it matters).
 */
@IntegrationTest
class MarkAllReadTest {

	private static final Instant T0 = Instant.parse("2026-12-01T08:00:00Z");

	@Autowired
	private NotificationRepository notifications;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private TransactionTemplate transaction;

	@Test
	void theBulkUpdateBypassesLoadedEntitiesThenClearsThem() {
		UUID user = UUID.randomUUID();
		UUID id = notifications.save(Notification.welcome(user, "Lan Pham", T0)).getId();
		notifications.save(Notification.welcome(user, "Lan Pham", T0.plusSeconds(1)));

		transaction.executeWithoutResult(status -> {
			Notification loaded = notifications.findById(id).orElseThrow(); // now managed by the persistence context
			assertThat(entityManager.contains(loaded)).isTrue();

			int count = notifications.markAllRead(user, T0.plusSeconds(60)); // one SQL UPDATE for both rows

			assertThat(count).isEqualTo(2);
			// The UPDATE went straight to the database: the Java object loaded before it was not touched...
			assertThat(loaded.isRead()).isFalse();
			// ...and clearAutomatically detached it, so the next read is a fresh SELECT showing the new value.
			assertThat(entityManager.contains(loaded)).isFalse();
			assertThat(notifications.findById(id).orElseThrow().getReadAt()).isEqualTo(T0.plusSeconds(60));
		});
	}

	@Test
	void pendingChangesAreFlushedBeforeTheBulkUpdate() {
		UUID user = UUID.randomUUID();
		UUID id = notifications.save(Notification.welcome(user, "Lan Pham", T0)).getId();

		transaction.executeWithoutResult(status -> {
			// Dirty checking would write this UPDATE at commit. flushAutomatically writes it now, before the bulk
			// UPDATE runs; otherwise clearAutomatically would discard it and the first read time would be lost.
			notifications.findById(id).orElseThrow().markRead(T0.plusSeconds(10));

			assertThat(notifications.markAllRead(user, T0.plusSeconds(60))).isZero();
		});

		assertThat(notifications.findById(id).orElseThrow().getReadAt()).isEqualTo(T0.plusSeconds(10));
	}
}
