package com.eduflow.notification.inbox;

import com.eduflow.common.security.AuthenticatedUser;
import com.eduflow.common.security.CurrentUser;
import com.eduflow.notification.inbox.MyNotificationsService.ReadAllResponse;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The notifications of the logged-in user (SCR06) and the bell's counter. The user comes from the token, never from
 * the request: nobody can read or change someone else's notifications.
 */
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
public class MyNotificationsController {

	private final MyNotificationsService myNotifications;

	public MyNotificationsController(MyNotificationsService myNotifications) {
		this.myNotifications = myNotifications;
	}

	/** Newest first, 20 per page by default ({@code ?page=0&size=20}). */
	@GetMapping
	public Page<NotificationResponse> list(Pageable pageable, @CurrentUser AuthenticatedUser user) {
		return myNotifications.list(user.id(), pageable);
	}

	/** The bell polls this. */
	@GetMapping("/unread-count")
	public UnreadCountResponse unreadCount(@CurrentUser AuthenticatedUser user) {
		return new UnreadCountResponse(myNotifications.unreadCount(user.id()));
	}

	@PostMapping("/{id}/read")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void markRead(@PathVariable UUID id, @CurrentUser AuthenticatedUser user) {
		myNotifications.markRead(user.id(), id);
	}

	@PostMapping("/read-all")
	public ReadAllResponse markAllRead(@CurrentUser AuthenticatedUser user) {
		return myNotifications.markAllRead(user.id());
	}

	public record UnreadCountResponse(long count) {
	}
}
