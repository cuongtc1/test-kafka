package com.eduflow.notification.monitor;

import com.eduflow.notification.monitor.ConsumerLagService.GroupLag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The consumer lag table of SCR10, polled by the page. Admins only. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class ConsumerLagController {

	private final ConsumerLagService lag;

	public ConsumerLagController(ConsumerLagService lag) {
		this.lag = lag;
	}

	@GetMapping("/api/admin/kafka/consumer-lag")
	public List<GroupLag> consumerLag() {
		return lag.lag();
	}
}
