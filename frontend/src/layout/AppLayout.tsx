import { Bell, LogOut } from "lucide-react"
import { Link, NavLink, Outlet, useNavigate } from "react-router"
import { homePath } from "@/auth/access"
import { useAuth } from "@/auth/auth-context"
import type { Session } from "@/auth/session"
import { Logo } from "@/components/Logo"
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
				<div className="flex flex-1 flex-col md:flex-row">
					<Sidebar session={session} />
					<main className="min-w-0 flex-1 p-4 md:p-6">
						<Outlet />
					</main>
				</div>
			</div>
		</UnreadCountProvider>
	)
}

/** Hover of the ghost buttons on the yellow band: the usual grey would look dirty there. */
const ON_BRAND = "hover:bg-brand-foreground/10 hover:text-brand-foreground"

function Header({ session }: { session: Session }) {
	const { signOut } = useAuth()
	const navigate = useNavigate()
	const { user } = session

	function logOut() {
		signOut()
		navigate("/login", { replace: true })
	}

	return (
		<header className="flex h-16 items-center gap-3 border-b-4 border-primary bg-brand px-4 text-brand-foreground">
			<Link to={homePath(user.role)} className="rounded-lg">
				<Logo />
			</Link>
			<div className="ml-auto flex items-center gap-2">
				<div className="hidden text-right text-sm leading-tight sm:block">
					<div className="font-semibold">{user.fullName}</div>
					<div className="text-xs">{user.role === "ADMIN" ? "Administrator" : "Student"}</div>
				</div>
				{user.role === "STUDENT" && <NotificationBell />}
				<Button variant="ghost" className={ON_BRAND} onClick={logOut}>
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
		<Button variant="ghost" size="icon" className={cn("relative", ON_BRAND)} asChild>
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

/** The menu as a line of stations: down the left side, or across the top on a narrow screen. */
function Sidebar({ session }: { session: Session }) {
	return (
		<aside className="shrink-0 border-b bg-sidebar px-2 py-3 text-sidebar-foreground md:w-60 md:border-r md:border-b-0 md:px-4 md:py-6">
			<nav aria-label="Main menu" className="flex md:flex-col">
				{MENU[session.user.role].map(({ to, label, icon: Icon }) => (
					<NavLink
						key={to}
						to={to}
						end={to === "/admin"} // the dashboard is not active on "/admin/courses", but the catalog is on a course
						className={cn(
							"group relative flex flex-1 flex-col items-center gap-1 rounded-lg text-center text-xs font-medium outline-none",
							"md:flex-none md:flex-row md:gap-2 md:py-1.5 md:text-left md:text-sm",
							// The track between the stations; it starts at the first one and ends at the last one
							"before:absolute before:inset-x-0 before:top-4 before:h-1 before:bg-sidebar-primary",
							"first:before:left-1/2 last:before:right-1/2",
							"md:before:inset-x-auto md:before:inset-y-0 md:before:left-4 md:before:h-auto md:before:w-1",
							"md:first:before:top-1/2 md:first:before:left-4 md:last:before:right-auto md:last:before:bottom-1/2",
						)}
					>
						<span className="relative flex size-9 shrink-0 items-center justify-center rounded-full border-4 border-sidebar-primary bg-sidebar text-sidebar-primary transition-colors group-focus-visible:ring-3 group-focus-visible:ring-sidebar-ring group-aria-[current=page]:bg-sidebar-primary group-aria-[current=page]:text-sidebar-primary-foreground">
							<Icon className="size-4" />
						</span>
						<span className="rounded-lg px-1.5 py-1 leading-tight transition-colors group-hover:bg-sidebar-accent group-hover:text-sidebar-accent-foreground group-aria-[current=page]:font-bold md:flex-1 md:px-2.5 md:py-2">
							{label}
						</span>
					</NavLink>
				))}
			</nav>
		</aside>
	)
}
