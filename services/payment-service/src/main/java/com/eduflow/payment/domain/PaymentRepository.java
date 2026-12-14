package com.eduflow.payment.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

	boolean existsByEnrollmentId(UUID enrollmentId);
}
