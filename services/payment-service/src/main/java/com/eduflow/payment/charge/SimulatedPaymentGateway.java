package com.eduflow.payment.charge;

import com.eduflow.payment.PaymentMessageKey;
import com.eduflow.payment.domain.PaymentSettingRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * A fake gateway: takes {@code eduflow.payment.delay} to answer, then declines a share of the payments given by the
 * failure rate in {@code payment_setting} (read on every charge, so an admin's change applies at once). A declined
 * payment gets one of three reasons at random.
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

	static final List<PaymentMessageKey> DECLINE_REASONS = List.of(PaymentMessageKey.SAGA_PAYMENT_DECLINED,
			PaymentMessageKey.SAGA_INSUFFICIENT_FUNDS, PaymentMessageKey.SAGA_CARD_EXPIRED);

	private final Supplier<BigDecimal> failureRate;
	private final Duration delay;
	private final RandomGenerator random;

	@Autowired
	public SimulatedPaymentGateway(PaymentSettingRepository settings,
			@Value("${eduflow.payment.delay:2s}") Duration delay) {
		this(() -> settings.current().getFailureRate(), delay, RandomGenerator.getDefault());
	}

	SimulatedPaymentGateway(Supplier<BigDecimal> failureRate, Duration delay, RandomGenerator random) {
		this.failureRate = failureRate;
		this.delay = delay;
		this.random = random;
	}

	@Override
	public Result charge(UUID enrollmentId, BigDecimal amount) {
		pause();
		if (random.nextDouble() < failureRate.get().doubleValue()) {
			return Result.decline(DECLINE_REASONS.get(random.nextInt(DECLINE_REASONS.size())));
		}
		return Result.approve();
	}

	private void pause() {
		if (delay.isZero()) {
			return;
		}
		try {
			Thread.sleep(delay);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while charging", e); // shutting down: Kafka redelivers
		}
	}
}
