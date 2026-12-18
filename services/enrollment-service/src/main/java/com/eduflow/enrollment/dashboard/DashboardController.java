package com.eduflow.enrollment.dashboard;

import com.eduflow.enrollment.dashboard.DashboardRepository.DailyCounts;
import com.eduflow.enrollment.dashboard.DashboardService.EnrollmentStatsResponse;
import com.eduflow.enrollment.dashboard.DashboardService.LatestEnrollmentResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The enrollment part of the admin dashboard (SCR07). Course figures come from course-service. */
@RestController
@RequestMapping("/api/admin/dashboard/enrollments")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardController {

	private final DashboardService dashboard;

	public DashboardController(DashboardService dashboard) {
		this.dashboard = dashboard;
	}

	/** {@code ?period=TODAY|WEEK|MONTH|ALL&zone=Asia/Ho_Chi_Minh} */
	@GetMapping
	public EnrollmentStatsResponse stats(@RequestParam(defaultValue = "WEEK") Period period,
			@RequestParam(defaultValue = "UTC") String zone) {
		return dashboard.stats(period, zone);
	}

	/** The chart: one row per day of the last 14, oldest first. */
	@GetMapping("/daily")
	public List<DailyCounts> daily(@RequestParam(defaultValue = "UTC") String zone) {
		return dashboard.daily(zone);
	}

	@GetMapping("/latest")
	public List<LatestEnrollmentResponse> latest() {
		return dashboard.latest();
	}
}
