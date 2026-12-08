package com.eduflow.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * The body of every error response of every EduFlow service.
 *
 * <pre>
 * {
 *   "status": 400,
 *   "messageKey": "common.error.validationFailed",
 *   "message": "Some fields are invalid. Please check them and try again.",
 *   "fieldErrors": [ { "field": "title", "messageKey": "common.validation.required", "message": "This field is required." } ],
 *   "path": "/api/courses",
 *   "timestamp": "2026-12-08T10:15:30Z"
 * }
 * </pre>
 *
 * @param messageKey for programs (the frontend can react to a specific key)
 * @param message for people: already translated, shown as-is
 * @param fieldErrors only for validation failures, omitted otherwise
 */
public record ApiErrorResponse(int status, String messageKey, String message,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldViolation> fieldErrors, String path, Instant timestamp) {

	/**
	 * One invalid field.
	 *
	 * @param messageKey the key of the validation message, or {@code null} when the constraint has no EduFlow key
	 */
	public record FieldViolation(String field, String messageKey, String message) {
	}
}
