package com.eduflow.user.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.error.ErrorType;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.user.UserMessageKey;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** The two layers that turn a taken email into HTTP 409, and the event of a new account, without a database. */
class RegistrationServiceTest {

	private final UserAccountRepository accounts = mock(UserAccountRepository.class);
	private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
	private final RegistrationService service = new RegistrationService(accounts, new BCryptPasswordEncoder(4),
			Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC), events);

	private final RegisterRequest request = new RegisterRequest("An Nguyen", " An@Example.com ", "Secret123");

	@Test
	void aNewAccountRaisesUserRegistered() {
		UUID id = UUID.randomUUID();
		when(accounts.saveAndFlush(any())).thenAnswer(call -> {
			UserAccount account = call.getArgument(0);
			ReflectionTestUtils.setField(account, "id", id); // what Hibernate does on INSERT
			return account;
		});

		service.register(request);

		verify(events).publishEvent(new UserRegistered(id, "an@example.com", "An Nguyen"));
	}

	@Test
	void anEmailFoundByTheFirstCheckIsRejectedBeforeAnyInsert() {
		when(accounts.existsByEmail("an@example.com")).thenReturn(true);

		assertThatThrownBy(() -> service.register(request)).satisfies(RegistrationServiceTest::isEmailTaken);
		verify(accounts, never()).saveAndFlush(any());
		verifyNoInteractions(events);
	}

	@Test
	void aSimultaneousSignUpThatLosesTheRaceStillGetsEmailTaken() {
		when(accounts.existsByEmail("an@example.com")).thenReturn(false);
		when(accounts.saveAndFlush(any())).thenThrow(integrityError(UserAccount.EMAIL_UNIQUE_CONSTRAINT));

		assertThatThrownBy(() -> service.register(request)).satisfies(RegistrationServiceTest::isEmailTaken);
		verifyNoInteractions(events);
	}

	@Test
	void otherIntegrityErrorsAreNotMistakenForATakenEmail() {
		DataIntegrityViolationException other = integrityError("ck_app_user_role");
		when(accounts.saveAndFlush(any())).thenThrow(other);

		assertThatThrownBy(() -> service.register(request)).isSameAs(other);
	}

	private static DataIntegrityViolationException integrityError(String constraint) {
		return new DataIntegrityViolationException("could not execute statement",
				new ConstraintViolationException("duplicate key", new SQLException("23505"), constraint));
	}

	private static void isEmailTaken(Throwable thrown) {
		assertThat(thrown).isInstanceOfSatisfying(BusinessException.class, ex -> {
			assertThat(ex.getType()).isEqualTo(ErrorType.CONFLICT);
			assertThat(ex.getMessageKey()).isEqualTo(UserMessageKey.REGISTER_EMAIL_TAKEN);
			assertThat(ex.getArgs()).containsExactly("an@example.com");
		});
	}
}
