import { BellRing, CheckCheck, CircleCheck, CircleX } from "lucide-react"
import { useState } from "react"
import { useNavigate } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { LoadError } from "@/components/LoadError"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import type { Page } from "@/courses/types"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { formatInstantDateTime } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"
import { cn } from "@/lib/utils"
import {
	type AppNotification,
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
				<h1 className="font-heading text-2xl font-semibold">Notifications</h1>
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
				<p className="rounded-xl border bg-card p-6 text-muted-foreground">
					{message("notifications.info.empty")}
				</p>
			) : (
				<>
					<ul className="flex flex-col overflow-hidden rounded-xl border bg-card text-card-foreground">
						{list.data.content.map((notification) => (
							<NotificationRow
								key={notification.id}
								notification={notification}
								onOpen={() => open(notification)}
							/>
						))}
					</ul>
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

const ICONS = {
	WELCOME: { icon: BellRing, className: "text-primary" },
	ENROLLMENT_CONFIRMED: { icon: CircleCheck, className: "text-success" },
	ENROLLMENT_CANCELLED: { icon: CircleX, className: "text-destructive" },
} as const

function NotificationRow({ notification, onOpen }: { notification: AppNotification; onOpen: () => void }) {
	const { icon: Icon, className } = ICONS[notification.type]
	return (
		<li className="border-b last:border-b-0">
			<button
				type="button"
				onClick={onOpen}
				className={cn(
					"flex w-full items-start gap-3 p-4 text-left transition-colors hover:bg-accent",
					!notification.read && "bg-primary/5",
				)}
			>
				<Icon className={cn("mt-0.5 size-5 shrink-0", className)} />
				<div className="flex min-w-0 flex-1 flex-col gap-0.5">
					<span className={cn("text-sm", notification.read ? "font-medium" : "font-semibold")}>
						{notification.title}
					</span>
					<span className="text-sm text-muted-foreground">{notification.body}</span>
					<span className="text-xs text-muted-foreground">
						{formatInstantDateTime(notification.createdAt)}
					</span>
				</div>
				{!notification.read && (
					<span className="mt-1.5 size-2 shrink-0 rounded-full bg-primary" aria-label="Unread" />
				)}
			</button>
		</li>
	)
}
