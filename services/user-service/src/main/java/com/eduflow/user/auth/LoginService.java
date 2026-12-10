package com.eduflow.user.auth;

import com.eduflow.common.error.BusinessException;
import com.eduflow.user.UserMessageKey;
import com.eduflow.user.account.UserAccount;
import com.eduflow.user.account.UserAccountRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks an email and password (SCR01).
 *
 * <p>
 * A failed login answers HTTP 400 {@code login.error.badCredentials}, not 401: for the frontend a 401 means "your
 * token is missing or expired, go to the login screen", while a failed login is a form error shown on that screen.
 * The answer is the same for an unknown email and a wrong password, so it does not reveal who has an account.
 */
@Service
public class LoginService {

	private final UserAccountRepository accounts;
	private final PasswordEncoder passwordEncoder;

	/**
	 * Hash of a random value, checked when the email is unknown: the request then costs one BCrypt check either way,
	 * so the response time does not reveal which emails exist either.
	 */
	private final String unknownUserHash;

	public LoginService(UserAccountRepository accounts, PasswordEncoder passwordEncoder) {
		this.accounts = accounts;
		this.passwordEncoder = passwordEncoder;
		this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	/**
	 * Read-only transaction: Hibernate does not keep snapshots of the loaded entities and never flushes, since nothing
	 * may change.
	 */
	@Transactional(readOnly = true)
	public UserAccount authenticate(LoginRequest request) {
		Optional<UserAccount> account = accounts.findByEmail(UserAccount.normalizeEmail(request.email()));
		String hash = account.map(UserAccount::getPasswordHash).orElse(unknownUserHash);
		boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
		return account.filter(found -> passwordMatches)
				.orElseThrow(() -> BusinessException.badRequest(UserMessageKey.LOGIN_BAD_CREDENTIALS));
	}
}
