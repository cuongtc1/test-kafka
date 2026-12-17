/** Prices are whole VND amounts (docs/architecture.md): "1.500.000 ₫". */
const VND = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 0 })

const DAY = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "short", year: "numeric" })
const TIME = new Intl.DateTimeFormat("en-GB", { hour: "2-digit", minute: "2-digit", second: "2-digit" })
const DAY_TIME = new Intl.DateTimeFormat("en-GB", {
	day: "numeric",
	month: "short",
	year: "numeric",
	hour: "2-digit",
	minute: "2-digit",
})

export function formatPrice(amount: number): string {
	return VND.format(amount)
}

/**
 * "2027-01-11" (a Java LocalDate) as "11 Jan 2027". Built from its parts on purpose: `new Date("2027-01-11")` means
 * midnight UTC, which is still the 10th in any timezone west of UTC.
 */
export function formatDate(isoDate: string): string {
	return DAY.format(toLocalDate(isoDate))
}

/** A moment (a Java Instant, "2026-12-16T01:30:00Z") as its day in the user's timezone: "16 Dec 2026". */
export function formatInstantDate(instant: string): string {
	return DAY.format(new Date(instant))
}

/** A moment with its local time: "16 Dec 2026, 08:30". */
export function formatInstantDateTime(instant: string): string {
	return DAY_TIME.format(new Date(instant))
}

/** A moment as its local time of day, to the second: "08:30:05". */
export function formatInstantTime(instant: string): string {
	return TIME.format(new Date(instant))
}

export function formatDateRange(startsOn: string, endsOn: string): string {
	return `${formatDate(startsOn)} - ${formatDate(endsOn)}`
}

/** Whole weeks between two dates, rounded up: a course of 6 weeks and 1 day lasts "7 weeks". */
export function weeksBetween(startsOn: string, endsOn: string): number {
	const days = (toLocalDate(endsOn).getTime() - toLocalDate(startsOn).getTime()) / 86_400_000
	return Math.max(1, Math.ceil(Math.round(days) / 7))
}

function toLocalDate(isoDate: string): Date {
	const [year, month, day] = isoDate.split("-").map(Number)
	return new Date(year, month - 1, day)
}
