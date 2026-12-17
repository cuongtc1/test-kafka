package com.eduflow.notification.monitor;

import com.eduflow.common.security.AuthenticatedUser;
import com.eduflow.common.security.CurrentUser;
import com.eduflow.notification.monitor.DeadLetterService.DeadLetterResponse;
import com.eduflow.notification.monitor.DeadLetterService.ReplayResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Dead Letter Topics of SCR10. Admins only. */
@RestController
@RequestMapping("/api/admin/dlt")
@PreAuthorize("hasRole('ADMIN')")
public class DeadLetterController {

	private final DeadLetterService deadLetters;

	public DeadLetterController(DeadLetterService deadLetters) {
		this.deadLetters = deadLetters;
	}

	@GetMapping
	public List<DeadLetterResponse> list() {
		return deadLetters.list();
	}

	/** A record is addressed by its place in the log: topic, partition, offset. */
	@PostMapping("/{topic}/{partition}/{offset}/replay")
	public ReplayResponse replay(@PathVariable String topic, @PathVariable int partition, @PathVariable long offset,
			@CurrentUser AuthenticatedUser admin) {
		return deadLetters.replay(topic, partition, offset, admin.id());
	}
}
