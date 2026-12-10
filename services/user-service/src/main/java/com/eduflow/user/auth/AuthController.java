package com.eduflow.user.auth;

import com.eduflow.common.message.MessageResolver;
import com.eduflow.user.UserMessageKey;
import com.eduflow.user.account.UserAccount;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-up and login. Public: listed in {@code eduflow.security.public-paths}. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final RegistrationService registration;
	private final LoginService login;
	private final AccessTokenIssuer tokens;
	private final MessageResolver messages;

	public AuthController(RegistrationService registration, LoginService login, AccessTokenIssuer tokens,
			MessageResolver messages) {
		this.registration = registration;
		this.login = login;
		this.tokens = tokens;
		this.messages = messages;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
		UserAccount account = registration.register(request);
		UserMessageKey key = UserMessageKey.REGISTER_CREATED;
		return new RegisterResponse(account.getId(), account.getEmail(), account.getFullName(), key.code(),
				messages.resolve(key));
	}

	@PostMapping("/login")
	public LoginResponse login(@Valid @RequestBody LoginRequest request) {
		UserAccount account = login.authenticate(request);
		AccessTokenIssuer.AccessToken token = tokens.issue(account);
		return new LoginResponse(token.value(), "Bearer", token.ttl().toSeconds(), new LoginResponse.User(
				account.getId(), account.getEmail(), account.getFullName(), account.getRole()));
	}
}
