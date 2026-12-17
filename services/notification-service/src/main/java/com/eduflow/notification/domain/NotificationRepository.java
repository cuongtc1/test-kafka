package com.eduflow.notification.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

	/** SCR06, newest first: served by {@code ix_notification_user}. */
	Page<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

	/** The bell. A derived count: {@code SELECT count(*) ... WHERE user_id = ? AND read_at IS NULL}. */
	long countByUserIdAndReadAtIsNull(UUID userId);

	/** One notification, only if it belongs to this user: someone else's id is "not found", never "forbidden". */
	Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

	/**
	 * "Mark all as read" in <em>one</em> SQL statement, instead of loading every unread notification and changing them
	 * one by one (N SELECTed rows, N UPDATEs at flush).
	 *
	 * <p>
	 * A JPQL {@code UPDATE} goes straight to the database and <em>bypasses the persistence context</em>: entities
	 * already loaded in this transaction keep their old {@code readAt}, and Hibernate does not know they changed.
	 * {@code flushAutomatically} first writes pending changes (so none is lost or applied after this);
	 * {@code clearAutomatically} then empties the persistence context, so the next read loads fresh rows instead of
	 * the stale copies. Both are off by default.
	 *
	 * @return how many notifications were unread
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE Notification n SET n.readAt = :at WHERE n.userId = :userId AND n.readAt IS NULL")
	int markAllRead(@Param("userId") UUID userId, @Param("at") Instant at);
}
