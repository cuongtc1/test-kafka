package com.eduflow.common.security;

/** The two EduFlow roles (docs/architecture.md section 7). */
public enum Role {

	ADMIN, STUDENT;

	/** The Spring Security authority, so that {@code @PreAuthorize("hasRole('ADMIN')")} matches. */
	public String authority() {
		return "ROLE_" + name();
	}
}
