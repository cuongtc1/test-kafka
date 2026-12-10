package com.eduflow.user.auth;

import java.util.UUID;

/**
 * Answer of a successful sign-up. No token: the frontend sends the user to the login screen (SCR01).
 *
 * @param messageKey for programs, like {@code ApiErrorResponse.messageKey}
 * @param message for people: already translated, shown as-is
 */
public record RegisterResponse(UUID id, String email, String fullName, String messageKey, String message) {
}
