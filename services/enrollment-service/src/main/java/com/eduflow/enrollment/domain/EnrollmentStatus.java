package com.eduflow.enrollment.domain;

/** Where an enrollment stands in the saga (docs/architecture.md, section 3). */
public enum EnrollmentStatus {

	/** Requested: waiting for a seat, then for the payment. */
	PENDING,

	/** Seat reserved and paid. */
	CONFIRMED,

	/** No seat, unknown course, or payment failed: see the reason code. */
	CANCELLED
}
