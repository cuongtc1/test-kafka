import type { EnrollmentStatus } from "@/enrollments/types"

export type Period = "TODAY" | "WEEK" | "MONTH" | "ALL"

/** The choices of the period select, in order. */
export const PERIODS: ReadonlyArray<{ value: Period; label: string }> = [
	{ value: "TODAY", label: "Today" },
	{ value: "WEEK", label: "Last 7 days" },
	{ value: "MONTH", label: "Last 30 days" },
	{ value: "ALL", label: "All time" },
]

export type CourseStats = {
	published: number
	drafts: number
	unpublished: number
	reservedSeats: number
	totalSeats: number
}

export type EnrollmentStats = {
	period: Period
	from: string | null
	total: number
	confirmed: number
	cancelled: number
	pending: number
	/** From 0 to 1; null when no enrollment finished in the period. */
	successRate: number | null
}

/** One day of the chart; `day` is "2026-12-18" in the admin's time zone. */
export type DailyEnrollments = { day: string; confirmed: number; cancelled: number; pending: number }

export type LatestEnrollment = {
	id: string
	courseId: string
	studentId: string
	studentName: string | null
	studentEmail: string | null
	status: EnrollmentStatus
	reason: string | null
	createdAt: string
}

/** The browser's time zone (e.g. "Asia/Ho_Chi_Minh"): the server counts days as the admin sees them. */
export function browserTimeZone(): string {
	return Intl.DateTimeFormat().resolvedOptions().timeZone
}

export function statsPath(period: Period, zone: string): string {
	return `/api/admin/dashboard/enrollments?period=${period}&zone=${encodeURIComponent(zone)}`
}

export function dailyPath(zone: string): string {
	return `/api/admin/dashboard/enrollments/daily?zone=${encodeURIComponent(zone)}`
}

/** 0.8 as "80%", rounded to a whole percent; "-" when there is nothing to divide. */
export function formatPercent(rate: number | null): string {
	return rate === null ? "-" : `${Math.round(rate * 100)}%`
}

/** "1 draft", "2 drafts". */
export function plural(count: number, word: string): string {
	return `${count} ${word}${count === 1 ? "" : "s"}`
}

/** Share of seats taken, 0 when there are no seats at all. */
export function seatUsage(stats: CourseStats): number {
	return stats.totalSeats === 0 ? 0 : stats.reservedSeats / stats.totalSeats
}

const SHORT_DAY = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short" })

/** "2026-12-18" (a calendar day) as "18 Dec", built from its parts so no time zone can shift it. */
export function shortDay(isoDate: string): string {
	const [year, month, day] = isoDate.split("-").map(Number)
	return SHORT_DAY.format(new Date(year, month - 1, day))
}
