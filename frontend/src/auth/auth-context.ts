import { createContext, useContext } from "react"
import type { ApiClient } from "@/lib/api"
import type { LoginResponse, Session } from "./session"

export type Auth = {
	/** The logged-in user, or null. */
	session: Session | null
	/** The API client, sending this session's token. */
	api: ApiClient
	/** Keeps the login answer as the session (step 4.3 calls it after POST /api/auth/login). */
	signIn(response: LoginResponse): Session
	signOut(): void
}

export const AuthContext = createContext<Auth | null>(null)

export function useAuth(): Auth {
	const auth = useContext(AuthContext)
	if (auth === null) {
		throw new Error("useAuth() must be used inside <AuthProvider>")
	}
	return auth
}
