import { Bell, GraduationCap, LogOut } from "lucide-react"
import { Link, NavLink, Outlet, useNavigate } from "react-router"
import { homePath } from "@/auth/access"
import { useAuth } from "@/auth/auth-context"
import type { Session } from "@/auth/session"
import { Button } from "@/components/ui/button"
import { cn } from "@/lib/utils"
import { badgeLabel } from "@/notifications/notifications"
import { useUnreadCount } from "@/notifications/unread-count"
import { UnreadCountProvider } from "@/notifications/UnreadCountProvider"
import { MENU } from "./menu"

/** The frame of every page after login: header on top, the role's menu on the left, the page on the right. */
export function AppLayout() {
	const { session } = useAuth()
	if (session === null) {
		return null // the route guard redirects before this renders
	}
	return (
		<UnreadCountProvider enabled={session.user.role === "STUDENT"}>
			<div className="flex min-h-svh flex-col">
				<Header session={session} />
				<div className="flex flex-1">
					<Sidebar session={session} />
					<main className="flex-1 p-6">
						<Outlet />
					</main>
				</div>
			</div>
		</UnreadCountProvider>
	)
}

function Header({ session }: { session: Session }) {
	const { signOut } = useAuth()
	const navigate = useNavigate()
	const { user } = session

	function logOut() {
		signOut()
		navigate("/login", { replace: true })
	}

	return (
		<header className="flex h-14 items-center gap-3 border-b bg-card px-4">
			<Link to={homePath(user.role)} className="flex items-center gap-2 font-heading text-lg font-semibold">
				<span className="flex size-8 items-center justify-center rounded-lg bg-primary text-primary-foreground">
					<GraduationCap className="size-5" />
				</span>
				EduFlow
			</Link>
			<div className="ml-auto flex items-center gap-2">
				<div className="hidden text-right text-sm leading-tight sm:block">
					<div className="font-medium">{user.fullName}</div>
					<div className="text-xs text-muted-foreground">
						{user.role === "ADMIN" ? "Administrator" : "Student"}
					</div>
				</div>
				{user.role === "STUDENT" && <NotificationBell />}
				<Button variant="outline" onClick={logOut}>
					<LogOut data-icon="inline-start" />
					Log out
				</Button>
			</div>
		</header>
	)
}

/** The bell links to SCR06; a badge shows how many notifications are unread. */
function NotificationBell() {
	const { count } = useUnreadCount()
	const label = badgeLabel(count)
	return (
		<Button variant="ghost" size="icon" className="relative" asChild>
			<Link to="/notifications" aria-label={label ? `Notifications, ${count} unread` : "Notifications"}>
				<Bell />
				{label && (
					<span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] leading-none font-semibold text-destructive-foreground">
						{label}
					</span>
				)}
			</Link>
		</Button>
	)
}

function Sidebar({ session }: { session: Session }) {
	return (
		<aside className="w-56 shrink-0 border-r bg-sidebar p-3 text-sidebar-foreground">
			<nav className="flex flex-col gap-1">
				{MENU[session.user.role].map(({ to, label, icon: Icon }) => (
					<NavLink
						key={to}
						to={to}
						end // "/admin" is active on the dashboard only, not on "/admin/courses"
						className={({ isActive }) =>
							cn(
								"flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium transition-colors",
								isActive
									? "bg-sidebar-primary text-sidebar-primary-foreground"
									: "hover:bg-sidebar-accent hover:text-sidebar-accent-foreground",
							)
						}
					>
						<Icon className="size-4" />
						{label}
					</NavLink>
				))}
			</nav>
		</aside>
	)
}
