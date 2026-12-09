package com.eduflow.contracts.event;

import static java.util.Objects.requireNonNull;

import java.util.UUID;

/** A student signed up. Consumed by notification-service (welcome email, local copy of the contact details). */
public record UserRegistered(UUID userId, String email, String fullName) implements EventPayload {

	public UserRegistered {
		requireNonNull(userId, "userId");
		requireNonNull(email, "email");
		requireNonNull(fullName, "fullName");
	}

	@Override
	public String key() {
		return userId.toString();
	}
}
