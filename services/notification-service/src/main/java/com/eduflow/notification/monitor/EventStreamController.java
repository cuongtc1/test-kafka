package com.eduflow.notification.monitor;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** The live event stream of SCR10. Admins only. */
@RestController
@RequestMapping("/api/admin/events")
@PreAuthorize("hasRole('ADMIN')")
public class EventStreamController {

	private final EventFeed feed;

	public EventStreamController(EventFeed feed) {
		this.feed = feed;
	}

	/**
	 * {@code text/event-stream}: the recent records, then each new one, as {@code event: event} messages whose data is
	 * a {@link MonitoredEvent}. The response stays open; the request thread is released at once (async request).
	 */
	@GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter stream() {
		return feed.subscribe();
	}
}
