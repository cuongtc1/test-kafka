package com.eduflow.payment.charge;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The simulation's odds, without a database: the failure rate is a plain supplier here. */
class SimulatedPaymentGatewayTest {

	private static final BigDecimal PRICE = new BigDecimal("1500000");

	@Test
	void aRateOfZeroApprovesEverything() {
		var gateway = gateway("0.00");

		assertThat(charge(gateway, 200)).allMatch(PaymentGateway.Result::approved);
	}

	@Test
	void aRateOfOneDeclinesEverythingWithEachOfTheReasons() {
		var gateway = gateway("1.00");

		List<PaymentGateway.Result> results = charge(gateway, 200);

		assertThat(results).noneMatch(PaymentGateway.Result::approved);
		assertThat(results).extracting(PaymentGateway.Result::declineReason)
				.containsOnlyElementsOf(SimulatedPaymentGateway.DECLINE_REASONS)
				.containsAll(SimulatedPaymentGateway.DECLINE_REASONS);
	}

	@Test
	void aRateOfOneQuarterDeclinesAboutAQuarter() {
		var gateway = gateway("0.25");

		long declined = charge(gateway, 4000).stream().filter(result -> !result.approved()).count();

		assertThat(declined).isBetween(850L, 1150L); // 1000 expected; the seeded random makes it repeatable
	}

	private static SimulatedPaymentGateway gateway(String rate) {
		return new SimulatedPaymentGateway(() -> new BigDecimal(rate), Duration.ZERO, new SplittableRandom(42));
	}

	private static List<PaymentGateway.Result> charge(PaymentGateway gateway, int times) {
		List<PaymentGateway.Result> results = new ArrayList<>();
		for (int i = 0; i < times; i++) {
			results.add(gateway.charge(UUID.randomUUID(), PRICE));
		}
		return results;
	}
}
