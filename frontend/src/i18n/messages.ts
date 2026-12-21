/**
 * Messages the frontend creates itself: client-side form checks, a server that cannot be reached...
 * Messages returned by the backend (`message` of a response) are displayed as-is, never rewritten here.
 *
 * Same rules as the backend's messages.properties (docs/rules/messages.md):
 * - key `<area>.<type>.<name>`, `type` one of error | success | info | warning | validation | confirm;
 * - grouped by area in the order of MESSAGE_AREAS, sorted by type then name inside an area;
 * - placeholders `{0}`, `{1}`...; no single quote (write "does not").
 * `messages.test.ts` checks all of this.
 */

/** `common` first, then the screens in SCR order (docs/screens.md), then `saga`. */
export const MESSAGE_AREAS = [
	"common",
	"login",
	"register",
	"catalog",
	"course-detail",
	"my-enrollments",
	"notifications",
	"dashboard",
	"course-admin",
	"enrollment-admin",
	"event-monitor",
	"saga",
] as const

export const messages = {
	// ================================================================
	// COMMON - shared by many screens
	// ================================================================
	"common.error.network": "Cannot reach the server. Check your connection and try again.",
	"common.error.pageNotFound": "This page does not exist.",
	"common.error.unexpected": "Something went wrong. Please try again later.",
	"common.validation.invalidEmail": "Please enter a valid email address.",
	"common.validation.required": "This field is required.",

	// ================================================================
	// SCR02 - Student sign-up (register)
	// ================================================================
	"register.validation.passwordTooShort": "Must be at least {0} characters.",

	// ================================================================
	// SCR03 - Course catalog (catalog)
	// ================================================================
	"catalog.info.noResults": "No course matches your search. Try other words or another topic.",

	// ================================================================
	// SCR04 - Course detail (course-detail)
	// ================================================================
	"course-detail.success.enrollRequested":
		"Your enrollment in {0} was received. You will be notified once your seat is confirmed.",

	// ================================================================
	// SCR05 - My courses (my-enrollments)
	// ================================================================
	"my-enrollments.info.noEnrollments": "You have not enrolled in any course yet. Find one in the catalog.",
	"my-enrollments.info.processing":
		"We are reserving your seat and processing the payment. This page updates by itself.",

	// ================================================================
	// SCR06 - Notifications (notifications)
	// ================================================================
	"notifications.info.empty": "No notification yet. You will find news about your enrollments here.",

	// ================================================================
	// SCR07 - Dashboard (dashboard)
	// ================================================================
	"dashboard.info.noEnrollments": "No enrollment yet.",
	"dashboard.info.noFinishedEnrollments": "No enrollment finished in this period.",

	// ================================================================
	// SCR08 - Course management (course-admin)
	// ================================================================
	"course-admin.confirm.unpublish": "Students will no longer find {0} in the catalog. Existing enrollments are kept.",
	"course-admin.error.endsBeforeStarts": "The end date must not be before the start date.",
	"course-admin.info.noResults": "No course matches these filters.",
	"course-admin.success.created": "{0} was created as a draft. Publish it to show it in the catalog.",
	"course-admin.success.published": "{0} is now in the catalog.",
	"course-admin.success.unpublished": "{0} was removed from the catalog.",
	"course-admin.success.updated": "The changes to {0} were saved.",
	"course-admin.validation.negativePrice": "Must not be negative.",
	"course-admin.validation.tooFewSeats": "Must be at least {0}.",
	"course-admin.validation.wholeAmount": "Must be a whole amount in VND, at most {0} digits.",

	// ================================================================
	// SCR09 - Enrollment management (enrollment-admin)
	// ================================================================
	"enrollment-admin.confirm.cancel":
		"The enrollment of {0} in {1} is still being processed. Its seat goes back to the course, and the student is told. A payment already on its way is not refunded.",
	"enrollment-admin.info.noEvents": "No event was recorded for this enrollment.",
	"enrollment-admin.info.noResults": "No enrollment matches these filters.",
	"enrollment-admin.info.rebuilt":
		"Rebuilt from the enrollment row: this enrollment is older than the timeline, so the seat and payment steps were not kept.",
	"enrollment-admin.info.tooLate": "Arrived after the cancellation: recorded, but it changed nothing.",
	"enrollment-admin.success.cancelled": "The enrollment of {0} was cancelled.",

	// ================================================================
	// SCR10 - Kafka monitor (event-monitor)
	// ================================================================
	"event-monitor.info.noDeadLetters": "No dead letter: every message was processed.",
	"event-monitor.info.noEvents": "Waiting for events. Enroll in a course to watch the saga go by.",
	"event-monitor.success.failureRateSaved": "From now on, {0}% of payments fail.",
	"event-monitor.validation.percent": "Enter a whole percent from 0 to 100.",
} as const satisfies Record<string, string>

export type MessageKey = keyof typeof messages

/** The text of `key`, with `{0}`, `{1}`... replaced by `args`. */
export function message(key: MessageKey, ...args: Array<string | number>): string {
	return format(messages[key], args)
}

/** Replaces `{0}`, `{1}`... in `text`. A placeholder without an argument is kept as is. */
export function format(text: string, args: ReadonlyArray<string | number>): string {
	return text.replace(/\{(\d+)\}/g, (placeholder, index: string) => {
		const position = Number(index)
		return position < args.length ? String(args[position]) : placeholder
	})
}
