import type { Role, Session } from "./session"

/** Where a role lands after login, or when it opens a page of the other role. */
export function homePath(role: Role): string {
	return role === "ADMIN" ? "/admin" : "/courses"
}

export type Access = { kind: "allow" } | { kind: "login" } | { kind: "redirect"; to: string }

/**
 * May this session open a page reserved for `required`? Only a convenience for the user: the backend checks the role
 * again on every call (a student's token gets 403 from /api/admin/...).
 */
export function accessTo(required: Role, session: Session | null): Access {
	if (session === null) {
		return { kind: "login" }
	}
	return session.user.role === required ? { kind: "allow" } : { kind: "redirect", to: homePath(session.user.role) }
}
