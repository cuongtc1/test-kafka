package com.eduflow.enrollment.dashboard;

import com.eduflow.common.error.BusinessException;
import com.eduflow.enrollment.EnrollmentMessageKey;
import com.eduflow.enrollment.ReasonTexts;
import com.eduflow.enrollment.dashboard.DashboardRepository.DailyCounts;
import com.eduflow.enrollment.dashboard.DashboardRepository.EnrollmentCounts;
import com.eduflow.enrollment.domain.EnrollmentStatus;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The enrollment figures of SCR07. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

	/** The chart covers today and the 13 days before. */
	static final int CHART_DAYS = 14;

	static final int LATEST = 10;

	private final DashboardRepository dashboard;
	private final ReasonTexts reasons;
	private final Clock clock;

	public DashboardService(DashboardRepository dashboard, ReasonTexts reasons, Clock clock) {
		this.dashboard = dashboard;
		this.reasons = reasons;
		this.clock = clock;
	}

	public EnrollmentStatsResponse stats(Period period, String zoneId) {
		ZoneId zone = zone(zoneId);
		Instant from = period.from(LocalDate.now(clock.withZone(zone)), zone);
		EnrollmentCounts counts = dashboard.countSince(from);
		long finished = counts.getConfirmed() + counts.getCancelled();
		Double successRate = finished == 0 ? null : (double) counts.getConfirmed() / finished;
		return new EnrollmentStatsResponse(period, period == Period.ALL ? null : from, counts.getTotal(),
				counts.getConfirmed(), counts.getCancelled(), counts.getPending(), successRate);
	}

	public List<DailyCounts> daily(String zoneId) {
		ZoneId zone = zone(zoneId);
		LocalDate today = LocalDate.now(clock.withZone(zone));
		LocalDate firstDay = today.minusDays(CHART_DAYS - 1L);
		return dashboard.countPerDay(firstDay, today, firstDay.atStartOfDay(zone).toInstant(), zone.getId());
	}

	public List<LatestEnrollmentResponse> latest() {
		return dashboard.findLatest(Limit.of(LATEST)).stream()
				.map(row -> new LatestEnrollmentResponse(row.id(), row.courseId(), row.studentId(), row.studentName(),
						row.studentEmail(), row.status(), reasons.of(row.reasonCode()), row.createdAt()))
				.toList();
	}

	/** The browser sends its own zone (e.g. Asia/Ho_Chi_Minh), so "today" is the admin's today, not the server's. */
	private static ZoneId zone(String zoneId) {
		try {
			return ZoneId.of(zoneId);
		}
		catch (DateTimeException ex) {
			throw BusinessException.badRequest(EnrollmentMessageKey.DASHBOARD_UNKNOWN_TIME_ZONE, zoneId);
		}
	}

	/**
	 * @param from the first moment counted; {@code null} for {@link Period#ALL}
	 * @param successRate confirmed / (confirmed + cancelled), from 0 to 1; {@code null} when none has finished
	 */
	public record EnrollmentStatsResponse(Period period, Instant from, long total, long confirmed, long cancelled,
			long pending, Double successRate) {
	}

	/** @param reason the cancellation reason as text, or {@code null} */
	public record LatestEnrollmentResponse(UUID id, UUID courseId, UUID studentId, String studentName,
			String studentEmail, EnrollmentStatus status, String reason, Instant createdAt) {
	}
}
