package com.eduflow.user.auth;

import com.eduflow.common.error.BusinessException;
import com.eduflow.common.security.Role;
import com.eduflow.contracts.event.UserRegistered;
import com.eduflow.user.UserMessageKey;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import java.time.Clock;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates student accounts (SCR02) and announces them with {@code UserRegistered}.
 *
 * <p>
 * A taken email is caught in two layers, both answered with HTTP 409 {@code register.error.emailTaken}:
 * <ol>
 * <li>{@code existsByEmail} before the INSERT: the usual case, with a clear message and no wasted BCrypt work.</li>
 * <li>The {@code uk_app_user_email} unique constraint: two sign-ups with the same email at the same moment both pass
 * layer 1, but the database lets only one INSERT through. Only the database can guarantee uniqueness.</li>
 * </ol>
 */
@Service
public class RegistrationService {

	private final UserAccountRepository accounts;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;
	private final ApplicationEventPublisher events;

	public RegistrationService(UserAccountRepository accounts, PasswordEncoder passwordEncoder, Clock clock,
			ApplicationEventPublisher events) {
		this.accounts = accounts;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.events = events;
	}

	@Transactional
	public UserAccount register(RegisterRequest request) {
		String email = UserAccount.normalizeEmail(request.email());
		if (accounts.existsByEmail(email)) {
			throw BusinessException.conflict(UserMessageKey.REGISTER_EMAIL_TAKEN, email);
		}
		var account = new UserAccount(email, request.fullName(), passwordEncoder.encode(request.password()),
				Role.STUDENT, clock.instant());
		UserAccount saved;
		try {
			// saveAndFlush, not save: save only queues the INSERT in the persistence context until commit, so a
			// constraint violation would surface after this method returns, outside this try block.
			saved = accounts.saveAndFlush(account);
		}
		catch (DataIntegrityViolationException ex) {
			if (violates(ex, UserAccount.EMAIL_UNIQUE_CONSTRAINT)) {
				throw BusinessException.conflict(UserMessageKey.REGISTER_EMAIL_TAKEN, email);
			}
			throw ex;
		}
		// An in-process Spring event, not Kafka yet: UserEventPublisher sends it only if this transaction commits
		events.publishEvent(new UserRegistered(saved.getId(), saved.getEmail(), saved.getFullName()));
		return saved;
	}

	/**
	 * Spring wraps Hibernate's {@link ConstraintViolationException}, which knows the name of the violated constraint
	 * (parsed from the PostgreSQL error). Checking the name keeps other integrity errors from posing as a taken email.
	 */
	static boolean violates(DataIntegrityViolationException ex, String constraintName) {
		return ex.getCause() instanceof ConstraintViolationException violation
				&& constraintName.equalsIgnoreCase(violation.getConstraintName());
	}
}
