package com.eduflow.notification.monitor;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The live event stream of SCR10: the last {@value #CAPACITY} records in memory, and the pages watching them.
 *
 * <p>
 * A page that subscribes first gets the recent records, then every new one as it arrives (Server-Sent Events: one
 * long HTTP response the server keeps writing to). Both happen under the same lock, so no record falls between the
 * two. The memory is lost when the service restarts: SCR10 is a live view, not an audit log.
 */
@Component
public class EventFeed {

	static final int CAPACITY = 200;

	/** The page reconnects by itself after this; a limit keeps forgotten tabs from holding a thread forever. */
	static final Duration TIMEOUT = Duration.ofMinutes(30);

	private static final Logger log = LoggerFactory.getLogger(EventFeed.class);

	private final Deque<MonitoredEvent> recent = new ArrayDeque<>();
	private final List<SseEmitter> subscribers = new ArrayList<>();

	synchronized void add(MonitoredEvent event) {
		recent.addLast(event);
		if (recent.size() > CAPACITY) {
			recent.removeFirst();
		}
		List.copyOf(subscribers).forEach(subscriber -> send(subscriber, event));
	}

	/** Oldest first. */
	public synchronized List<MonitoredEvent> recent() {
		return List.copyOf(recent);
	}

	synchronized SseEmitter subscribe() {
		SseEmitter subscriber = new SseEmitter(TIMEOUT.toMillis());
		subscriber.onCompletion(() -> unsubscribe(subscriber));
		subscriber.onTimeout(() -> unsubscribe(subscriber));
		subscriber.onError(error -> unsubscribe(subscriber));
		subscribers.add(subscriber);
		// The server sends the response headers with the first byte. Without one now, a page that opens before any event
		// would look like it is still connecting until the next heartbeat
		sendComment(subscriber, "connected");
		recent.forEach(event -> send(subscriber, event));
		return subscriber;
	}

	synchronized int subscriberCount() {
		return subscribers.size();
	}

	/**
	 * A comment line every 20 seconds: an idle connection would otherwise look dead to proxies, and a closed tab is
	 * only noticed when writing to it fails.
	 */
	@Scheduled(fixedRate = 20_000)
	synchronized void heartbeat() {
		List.copyOf(subscribers).forEach(subscriber -> sendComment(subscriber, "heartbeat"));
	}

	/** A line the page ignores: it only shows that the connection is alive. */
	private void sendComment(SseEmitter subscriber, String comment) {
		try {
			subscriber.send(SseEmitter.event().comment(comment));
		}
		catch (IOException ex) {
			drop(subscriber, ex);
		}
	}

	private void send(SseEmitter subscriber, MonitoredEvent event) {
		try {
			subscriber.send(SseEmitter.event().name("event").data(event, MediaType.APPLICATION_JSON));
		}
		catch (IOException ex) {
			drop(subscriber, ex);
		}
	}

	/** The page went away (closed tab, lost network): forget it. The records stay for the other pages. */
	private void drop(SseEmitter subscriber, IOException ex) {
		log.debug("Dropping a monitor subscriber: {}", ex.getMessage());
		unsubscribe(subscriber);
		subscriber.completeWithError(ex);
	}

	private synchronized void unsubscribe(SseEmitter subscriber) {
		subscribers.remove(subscriber);
	}
}
