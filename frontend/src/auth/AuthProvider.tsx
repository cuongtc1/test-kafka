import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react"
import { createApiClient } from "@/lib/api"
import { AuthContext, type Auth } from "./auth-context"
import { clearSession, loadSession, saveSession, sessionFromLogin, type LoginResponse } from "./session"

/** Holds the session for the whole app. The route guards react to it: no session means the login page. */
export function AuthProvider({ children }: { children: ReactNode }) {
	const [session, setSession] = useState(() => loadSession())

	const signOut = useCallback(() => {
		clearSession()
		setSession(null)
	}, [])

	const signIn = useCallback((response: LoginResponse) => {
		const created = sessionFromLogin(response)
		saveSession(created)
		setSession(created)
		return created
	}, [])

	// The token is read from storage on every call: loadSession() also drops an expired one
	const api = useMemo(
		() => createApiClient({ getToken: () => loadSession()?.accessToken ?? null, onUnauthorized: signOut }),
		[signOut],
	)

	// End the session when the token expires, even if no API call notices it
	useEffect(() => {
		if (session === null) {
			return
		}
		const timer = window.setTimeout(signOut, Math.max(0, session.expiresAt - Date.now()))
		return () => window.clearTimeout(timer)
	}, [session, signOut])

	// A login or logout in another tab applies here too
	useEffect(() => {
		const onStorage = () => setSession(loadSession())
		window.addEventListener("storage", onStorage)
		return () => window.removeEventListener("storage", onStorage)
	}, [])

	const auth = useMemo<Auth>(() => ({ session, api, signIn, signOut }), [session, api, signIn, signOut])
	return <AuthContext value={auth}>{children}</AuthContext>
}
