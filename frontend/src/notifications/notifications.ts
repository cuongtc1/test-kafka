import type { Page } from "@/courses/types"
import { formatInstantDate } from "@/lib/format"

export type NotificationType = "WELCOME" | "ENROLLMENT_CONFIRMED" | "ENROLLMENT_CANCELLED"

/** One notification of GET /api/notifications, its texts already rendered by notification-service. */
export type AppNotification = {
	id: string
	type: NotificationType
	title: string
	body: string
	/** The course it is about; null for the welcome notification. */
	courseId: string | null
	read: boolean
	createdAt: string
}

export type ReadAllResponse = { count: number; messageKey: string; message: string }

/** The bell asks for the unread count this often, and right after the student reads something. */
export const UNREAD_POLL_MS = 30_000

/** SCR06 shows this many, then "Load more" asks for this many more. */
export const PAGE_STEP = 20

/** The backend's max-page-size: "Load more" stops there (older ones stay in the database). */
export const MAX_SHOWN = 100

export function notificationsPath(size: number): string {
	return `/api/notifications?size=${size}`
}

/** Whether "Load more" can show anything new. */
export function hasMore(page: Page<AppNotification> | undefined, size: number): boolean {
	return page !== undefined && page.content.length < page.page.totalElements && size < MAX_SHOWN
}

export function nextSize(size: number): number {
	return Math.min(size + PAGE_STEP, MAX_SHOWN)
}

/** The bell badge: nothing when all is read, "9+" past nine so it stays one small circle. */
export function badgeLabel(count: number | undefined): string | null {
	if (count === undefined || count <= 0) {
		return null
	}
	return count > 9 ? "9+" : String(count)
}

export type Day = { label: string; notifications: AppNotification[] }

/** Splits the list (newest first) by day, in the user's timezone: "Today", "Yesterday", then dates. */
export function byDay(notifications: readonly AppNotification[], now = new Date()): Day[] {
	const yesterday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 1)
	const names = new Map([
		[formatInstantDate(yesterday.toISOString()), "Yesterday"],
		[formatInstantDate(now.toISOString()), "Today"],
	])
	const days: Day[] = []
	for (const notification of notifications) {
		const date = formatInstantDate(notification.createdAt)
		const label = names.get(date) ?? date
		const last = days.at(-1)
		if (last?.label === label) {
			last.notifications.push(notification)
		} else {
			days.push({ label, notifications: [notification] })
		}
	}
	return days
}
