package com.eduflow.common.security;

import static java.util.Objects.requireNonNull;

import java.util.Set;
import java.util.UUID;

/** The logged-in user, read from a valid JWT. Get it in a controller with {@link CurrentUser @CurrentUser}. */
public record AuthenticatedUser(UUID id, String email, String name, Set<Role> roles) {

	public AuthenticatedUser {
		requireNonNull(id, "id");
		requireNonNull(email, "email");
		requireNonNull(name, "name");
		roles = Set.copyOf(roles);
	}

	public boolean hasRole(Role role) {
		return roles.contains(role);
	}
}
