import type { EnrollmentStatus } from "./types"

/** Shapes and helpers of the SCR09 enrollment management screen (enrollment-service `/api/admin/enrollments`). */

/** One row of GET /api/admin/enrollments. Student name and email are `null` for a student the service never heard of. */
export type AdminEnrollment = {
	id: string
	courseId: string
	studentId: string
	studentName: string | null
	studentEmail: string | null
	status: EnrollmentStatus
	reasonCode: string | null
	reason: string | null
	createdAt: string
	updatedAt: string
}

export type SagaEventType =
	| "ENROLLMENT_REQUESTED"
	| "SEAT_RESERVED"
	| "SEAT_REJECTED"
	| "PAYMENT_COMPLETED"
	| "PAYMENT_FAILED"
	| "ENROLLMENT_CONFIRMED"
	| "ENROLLMENT_CANCELLED"

/** One saga event. `eventId` is `null` for steps rebuilt from enrollments older than the timeline (step 7.2a). */
export type TimelineEntry = {
	eventId: string | null
	type: SagaEventType
	reasonCode: string | null
	reason: string | null
	occurredAt: string
	recordedAt: string
}

/** GET /api/admin/enrollments/{id} */
export type EnrollmentDetail = { enrollment: AdminEnrollment; timeline: TimelineEntry[] }

export type StepTone = "neutral" | "success" | "failure"

/** How each event reads in the timeline, and the service that published it. */
export const STEPS: Record<SagaEventType, { label: string; source: string; tone: StepTone }> = {
	ENROLLMENT_REQUESTED: { label: "Enrollment requested", source: "enrollment-service", tone: "neutral" },
	SEAT_RESERVED: { label: "Seat reserved", source: "course-service", tone: "neutral" },
	SEAT_REJECTED: { label: "Seat rejected", source: "course-service", tone: "failure" },
	PAYMENT_COMPLETED: { label: "Payment completed", source: "payment-service", tone: "neutral" },
	PAYMENT_FAILED: { label: "Payment failed", source: "payment-service", tone: "failure" },
	ENROLLMENT_CONFIRMED: { label: "Enrollment confirmed", source: "enrollment-service", tone: "success" },
	ENROLLMENT_CANCELLED: { label: "Enrollment cancelled", source: "enrollment-service", tone: "failure" },
}

/** The step for a type this screen does not know yet (an event added later): shown, never hidden. */
export function stepOf(type: string): { label: string; source: string; tone: StepTone } {
	return STEPS[type as SagaEventType] ?? { label: type, source: "unknown service", tone: "neutral" }
}

/**
 * Time between the event's creation (publishing service) and its storage here: outbox relay, Kafka, consumer.
 * `null` for rebuilt steps, whose two times are the same by construction.
 */
export function timeOnTheWay(entry: TimelineEntry): string | null {
	if (entry.eventId === null) {
		return null
	}
	const ms = Math.max(0, Date.parse(entry.recordedAt) - Date.parse(entry.occurredAt))
	return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`
}

/** Reason code of a manual cancellation: the only one after which an answer of the saga may still arrive. */
const CANCELLED_BY_ADMIN = "saga.error.cancelledByAdmin"

/**
 * True for an answer this enrollment received after an admin had cancelled it. Compared by the time it was recorded:
 * a payment may have been made just before the cancellation and still arrive after it.
 */
export function arrivedTooLate(entry: TimelineEntry, { enrollment, timeline }: EnrollmentDetail): boolean {
	const cancelled = timeline.find((other) => other.type === "ENROLLMENT_CANCELLED")
	return (
		enrollment.reasonCode === CANCELLED_BY_ADMIN &&
		cancelled !== undefined &&
		Date.parse(entry.recordedAt) > Date.parse(cancelled.recordedAt)
	)
}

const STATUSES: readonly EnrollmentStatus[] = ["PENDING", "CONFIRMED", "CANCELLED"]

/** The table's filters, kept in the URL (?student, course, status, 1-based page). */
export type EnrollmentQuery = {
	student: string
	courseId: string | null
	status: EnrollmentStatus | null
	page: number
}

export function readEnrollmentQuery(params: URLSearchParams): EnrollmentQuery {
	const page = Number.parseInt(params.get("page") ?? "", 10)
	const status = params.get("status")
	return {
		student: params.get("student")?.trim() ?? "",
		courseId: params.get("course") || null,
		status: STATUSES.find((known) => known === status) ?? null,
		page: Number.isInteger(page) && page >= 1 ? page : 1,
	}
}

export function toSearchParams(query: EnrollmentQuery): URLSearchParams {
	const params = new URLSearchParams()
	if (query.student !== "") {
		params.set("student", query.student)
	}
	if (query.courseId !== null) {
		params.set("course", query.courseId)
	}
	if (query.status !== null) {
		params.set("status", query.status)
	}
	if (query.page > 1) {
		params.set("page", String(query.page))
	}
	return params
}

/** GET /api/admin/enrollments: newest first, 0-based page of 20. */
export function adminEnrollmentsApiPath(query: EnrollmentQuery): string {
	const params = new URLSearchParams({ page: String(query.page - 1) })
	if (query.student !== "") {
		params.set("student", query.student)
	}
	if (query.courseId !== null) {
		params.set("courseId", query.courseId)
	}
	if (query.status !== null) {
		params.set("status", query.status)
	}
	return `/api/admin/enrollments?${params}`
}

/**
 * The course filter's choices: course-service's admin list, every status, newest first. One page of 50 (its
 * maximum) is enough for this project; a course beyond it is still shown in the table, only not offered here.
 */
export const COURSE_CHOICES_PATH = "/api/admin/courses?size=50"
