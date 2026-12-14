package com.eduflow.payment.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentSettingRepository extends JpaRepository<PaymentSetting, Short> {

	/** The one row inserted by V1. */
	default PaymentSetting current() {
		return findById(PaymentSetting.ID).orElseThrow(() -> new IllegalStateException("payment_setting row 1 missing"));
	}
}
