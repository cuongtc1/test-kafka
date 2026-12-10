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
	private final MessageResolver messages;

	public AuthController(RegistrationService registration, MessageResolver messages) {
		this.registration = registration;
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
}
