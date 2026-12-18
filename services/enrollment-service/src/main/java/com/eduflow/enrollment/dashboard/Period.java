package com.eduflow.enrollment.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The period the dashboard cards count over. Periods are whole calendar days in the admin's time zone: "7 days" is
 * today and the 6 days before it, from midnight.
 */
public enum Period {

	TODAY(1), WEEK(7), MONTH(30), ALL(0);

	private final int days;

	Period(int days) {
		this.days = days;
	}

	/** The first moment counted; the epoch for {@link #ALL}, so one query fits every period. */
	Instant from(LocalDate today, ZoneId zone) {
		if (this == ALL) {
			return Instant.EPOCH;
		}
		return today.minusDays(days - 1L).atStartOfDay(zone).toInstant();
	}
}
