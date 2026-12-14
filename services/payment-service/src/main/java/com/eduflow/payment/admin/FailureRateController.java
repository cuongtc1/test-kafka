package com.eduflow.payment.admin;

import com.eduflow.common.message.CommonValidation;
import com.eduflow.payment.PaymentValidation;
import com.eduflow.payment.domain.PaymentSetting;
import com.eduflow.payment.domain.PaymentSettingRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The share of simulated payments that fail (SCR10 adjusts it in step 6.3). Raising it exercises the compensation
 * path of the saga. Admins only. Too small for a service class: the controller reads and changes the setting itself.
 */
@RestController
@RequestMapping("/api/admin/payments/failure-rate")
@PreAuthorize("hasRole('ADMIN')")
public class FailureRateController {

	private final PaymentSettingRepository settings;
	private final Clock clock;

	public FailureRateController(PaymentSettingRepository settings, Clock clock) {
		this.settings = settings;
		this.clock = clock;
	}

	@GetMapping
	@Transactional(readOnly = true)
	public FailureRateResponse get() {
		return FailureRateResponse.of(settings.current());
	}

	/** Applies to the next payment: the gateway reads the rate on every charge. */
	@PutMapping
	@Transactional
	public FailureRateResponse change(@Valid @RequestBody FailureRateRequest request) {
		PaymentSetting setting = settings.current();
		setting.changeFailureRate(request.failureRate(), clock.instant());
		settings.flush(); // write now, so the answer is what is stored
		return FailureRateResponse.of(setting);
	}

	public record FailureRateRequest(@NotNull(message = CommonValidation.REQUIRED) @DecimalMin(value = "0",
			message = PaymentValidation.FAILURE_RATE_RANGE) @DecimalMax(value = "1",
					message = PaymentValidation.FAILURE_RATE_RANGE) @Digits(integer = 1, fraction = 2,
							message = PaymentValidation.FAILURE_RATE_RANGE) BigDecimal failureRate) {
	}

	public record FailureRateResponse(BigDecimal failureRate, Instant updatedAt) {

		static FailureRateResponse of(PaymentSetting setting) {
			return new FailureRateResponse(setting.getFailureRate(), setting.getUpdatedAt());
		}
	}
}
