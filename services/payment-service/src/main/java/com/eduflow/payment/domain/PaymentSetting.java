package com.eduflow.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** The single row of {@code payment_setting} (id 1), inserted by the V1 migration. */
@Entity
@Table(name = "payment_setting")
public class PaymentSetting {

	public static final short ID = 1;

	@Id
	private short id;

	/** Share of payments declined: 0.00 to 1.00, two decimals. */
	@Column(name = "failure_rate", nullable = false, precision = 3, scale = 2)
	private BigDecimal failureRate;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** For Hibernate only. */
	protected PaymentSetting() {
	}

	public void changeFailureRate(BigDecimal failureRate, Instant at) {
		this.failureRate = failureRate;
		this.updatedAt = at;
	}

	public BigDecimal getFailureRate() {
		return failureRate;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
