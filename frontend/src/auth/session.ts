/** Roles carried by the JWT and the login answer (user-service's Role enum). */
export type Role = "STUDENT" | "ADMIN"

export type SessionUser = { id: string; email: string; fullName: string; role: Role }

/** Answer of POST /api/auth/login. `expiresIn` is in seconds. */
export type LoginResponse = { accessToken: string; tokenType: string; expiresIn: number; user: SessionUser }

/** The logged-in user, kept between page reloads. `expiresAt` is a timestamp in milliseconds. */
export type Session = { accessToken: string; expiresAt: number; user: SessionUser }

/**
 * localStorage keeps the session across tabs and reloads until the token expires (1 h, no refresh token).
 * Any script running on the page can read it, so the page must never run untrusted code (React escapes output).
 * An HttpOnly cookie would hide the token from scripts but needs CSRF protection: not worth it for this project.
 */
const STORAGE_KEY = "eduflow.session"

export function sessionFromLogin(response: LoginResponse, now = Date.now()): Session {
	return { accessToken: response.accessToken, expiresAt: now + response.expiresIn * 1000, user: response.user }
}

export function isExpired(session: Session, now = Date.now()): boolean {
	return now >= session.expiresAt
}

/** The stored session, or null when there is none, it is unreadable, or it has expired (then it is removed). */
export function loadSession(storage: Storage = localStorage, now = Date.now()): Session | null {
	const raw = storage.getItem(STORAGE_KEY)
	if (raw === null) {
		return null
	}
	const session = parse(raw)
	if (session === null || isExpired(session, now)) {
		storage.removeItem(STORAGE_KEY)
		return null
	}
	return session
}

export function saveSession(session: Session, storage: Storage = localStorage): void {
	storage.setItem(STORAGE_KEY, JSON.stringify(session))
}

export function clearSession(storage: Storage = localStorage): void {
	storage.removeItem(STORAGE_KEY)
}

function parse(raw: string): Session | null {
	try {
		const value = JSON.parse(raw) as Partial<Session> | null
		const user = value?.user
		const valid =
			typeof value?.accessToken === "string" &&
			typeof value.expiresAt === "number" &&
			typeof user?.id === "string" &&
			(user.role === "STUDENT" || user.role === "ADMIN")
		return valid ? (value as Session) : null
	} catch {
		return null
	}
}
