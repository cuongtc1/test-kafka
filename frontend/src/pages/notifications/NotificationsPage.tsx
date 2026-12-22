import { BellRing, Check, CheckCheck, X } from "lucide-react"
import { useState } from "react"
import { useNavigate } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { LoadError } from "@/components/LoadError"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import type { Page } from "@/courses/types"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { formatInstantTime } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"
import { cn } from "@/lib/utils"
import {
	type AppNotification,
	byDay,
	hasMore,
	nextSize,
	notificationsPath,
	PAGE_STEP,
	type ReadAllResponse,
} from "@/notifications/notifications"
import { useUnreadCount } from "@/notifications/unread-count"

/**
 * SCR06: the student's notifications, newest first. Opening one marks it as read (and goes to its course, if any);
 * "Mark all as read" is one bulk UPDATE on the backend. "Load more" asks for a bigger first page instead of the next
 * page, so a notification arriving in the meantime never shifts one into two pages.
 */
export function NotificationsPage() {
	const { api } = useAuth()
	const navigate = useNavigate()
	const unread = useUnreadCount()
	const [size, setSize] = useState(PAGE_STEP)
	const list = useApiGet<Page<AppNotification>>(notificationsPath(size))
	const [markingAll, setMarkingAll] = useState(false)

	function changed() {
		list.reload()
		unread.refresh()
	}

	async function open(notification: AppNotification) {
		if (!notification.read) {
			try {
				await api.post(`/api/notifications/${notification.id}/read`)
				changed()
			} catch (error) {
				toast.error(error instanceof ApiError ? error.message : message("common.error.unexpected"))
				return
			}
		}
		if (notification.courseId !== null) {
			navigate(`/courses/${notification.courseId}`)
		}
	}

	async function markAllRead() {
		setMarkingAll(true)
		try {
			const result = await api.post<ReadAllResponse>("/api/notifications/read-all")
			toast.success(result.message)
			changed()
		} catch (error) {
			toast.error(error instanceof ApiError ? error.message : message("common.error.unexpected"))
		} finally {
			setMarkingAll(false)
		}
	}

	return (
		<div className="flex max-w-3xl flex-col gap-6">
			<div className="flex flex-wrap items-center justify-between gap-3">
				<h1 className="font-heading text-4xl font-bold tracking-tight">Notifications</h1>
				<Button variant="outline" onClick={markAllRead} disabled={markingAll || !unread.count}>
					<CheckCheck data-icon="inline-start" />
					Mark all as read
				</Button>
			</div>
			{list.data === undefined ? (
				list.error ? (
					<LoadError error={list.error} onRetry={list.reload} />
				) : (
					<Skeleton className="h-40 rounded-xl" />
				)
			) : list.data.content.length === 0 ? (
				<p className="rounded-2xl border bg-card p-6 text-muted-foreground">
					{message("notifications.info.empty")}
				</p>
			) : (
				<>
					{byDay(list.data.content).map((day) => (
						<section key={day.label} className="flex flex-col gap-2">
							<h2 className="font-heading text-xl font-bold">{day.label}</h2>
							<ul className="flex flex-col">
								{day.notifications.map((notification) => (
									<NotificationRow
										key={notification.id}
										notification={notification}
										onOpen={() => open(notification)}
									/>
								))}
							</ul>
						</section>
					))}
					{hasMore(list.data, size) && (
						<Button
							variant="outline"
							className="self-center"
							disabled={list.loading}
							onClick={() => setSize(nextSize(size))}
						>
							Load more
						</Button>
					)}
				</>
			)}
		</div>
	)
}

const LOOK = {
	WELCOME: { Icon: BellRing, className: "bg-primary text-brand" },
	ENROLLMENT_CONFIRMED: { Icon: Check, className: "bg-success text-success-foreground" },
	ENROLLMENT_CANCELLED: { Icon: X, className: "bg-destructive text-destructive-foreground" },
} as const

/** One stop on the day's track. An unread one stands out by its yellow card and the word "New", not by color alone. */
function NotificationRow({ notification, onOpen }: { notification: AppNotification; onOpen: () => void }) {
	const { Icon, className } = LOOK[notification.type]
	return (
		<li className="group/row relative flex gap-4 pb-3 last:pb-0">
			<span className="absolute top-7 -bottom-7 left-4 w-1 bg-primary group-last/row:hidden" aria-hidden />
			<span
				className={cn(
					"relative mt-3 flex size-9 shrink-0 items-center justify-center rounded-full border-4 border-background [&_svg]:size-4",
					className,
				)}
			>
				<Icon strokeWidth={3} />
			</span>
			<button
				type="button"
				onClick={onOpen}
				className={cn(
					"flex min-w-0 flex-1 flex-col gap-1 rounded-2xl border bg-card px-5 py-4 text-left text-card-foreground transition-shadow hover:shadow-md focus-visible:ring-3 focus-visible:ring-ring focus-visible:outline-none",
					!notification.read && "border-brand bg-accent",
				)}
			>
				<span className="flex w-full items-start justify-between gap-3">
					<span className={notification.read ? "font-medium" : "font-bold"}>{notification.title}</span>
					{!notification.read && <Badge className="bg-highlight text-highlight-foreground">New</Badge>}
				</span>
				<span className="text-sm">{notification.body}</span>
				<span className="text-xs text-muted-foreground tabular-nums">
					{formatInstantTime(notification.createdAt)}
				</span>
			</button>
		</li>
	)
}
