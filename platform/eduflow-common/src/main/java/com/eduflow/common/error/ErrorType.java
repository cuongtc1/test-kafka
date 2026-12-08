package com.eduflow.common.error;

/**
 * What kind of business failure happened. The web layer maps it to an HTTP status; Kafka consumers can ignore it.
 */
public enum ErrorType {

	/** The request itself is wrong (HTTP 400). */
	BAD_REQUEST,

	/** The requested data does not exist (HTTP 404). */
	NOT_FOUND,

	/** The data changed in between, or the action clashes with the current state (HTTP 409). */
	CONFLICT,

	/** The request is well-formed but breaks a business rule (HTTP 422). */
	BUSINESS_RULE
}
