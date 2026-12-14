import { Navigate, Outlet, useLocation } from "react-router"
import { accessTo, homePath } from "./access"
import { useAuth } from "./auth-context"
import type { Role } from "./session"

/** Layout route: renders its child routes only for `role`; otherwise to the login page or the user's home. */
export function RequireRole({ role }: { role: Role }) {
	const { session } = useAuth()
	const location = useLocation()
	const access = accessTo(role, session)
	if (access.kind === "login") {
		// Remember the page, so the login (step 4.3) can come back to it
		return <Navigate to="/login" replace state={{ from: location.pathname }} />
	}
	if (access.kind === "redirect") {
		return <Navigate to={access.to} replace />
	}
	return <Outlet />
}

/**
 * Layout route for the login and sign-up pages: a logged-in user leaves them, to the page that sent them to the login
 * (if any), else home. This is also what moves the user on right after a successful login.
 */
export function PublicOnly() {
	const { session } = useAuth()
	const location = useLocation()
	if (session === null) {
		return <Outlet />
	}
	const from = (location.state as { from?: string } | null)?.from
	return <Navigate to={from ?? homePath(session.user.role)} replace />
}

/** "/": the user's home, or the login page. */
export function HomeRedirect() {
	const { session } = useAuth()
	return <Navigate to={session === null ? "/login" : homePath(session.user.role)} replace />
}
