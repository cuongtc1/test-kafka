import type { MyEnrollment, SagaEventType } from "./types"

export type StopState = "passed" | "ahead" | "failed"

export type Stop = {
	label: string
	state: StopState
	/** When the enrollment got here; `null` when it did not, or when nobody recorded it (step 7.2a). */
	at: string | null
}

/** An enrollment as a journey along the four stations of the saga. */
export type Journey = {
	stops: Stop[]
	/** Where the enrollment is on the track: 0 is the first station, 1 the last one. */
	position: number
	/** The saga is still running: the train is on its way to the next station. */
	moving: boolean
}

const STATIONS: { label: string; type: SagaEventType }[] = [
	{ label: "Requested", type: "ENROLLMENT_REQUESTED" },
	{ label: "Seat reserved", type: "SEAT_RESERVED" },
	{ label: "Paid", type: "PAYMENT_COMPLETED" },
	{ label: "Enrolled", type: "ENROLLMENT_CONFIRMED" },
]
const LAST = STATIONS.length - 1

const SEAT_REASONS = ["saga.error.courseUnavailable", "saga.error.seatUnavailable"]
const CANCELLED_BY_ADMIN = "saga.error.cancelledByAdmin"

export function journeyOf(enrollment: Pick<MyEnrollment, "status" | "reasonCode" | "steps">): Journey {
	const { status } = enrollment
	const ended = enrollment.steps.findIndex((step) => step.type === "ENROLLMENT_CANCELLED")
	// After a manual cancellation the late answers of the other services are still recorded: not part of the journey
	const steps = ended < 0 ? enrollment.steps : enrollment.steps.slice(0, ended)
	const timeOf = (type: SagaEventType) => steps.find((step) => step.type === type)?.occurredAt ?? null

	// The seat and payment answers come from two topics, so "paid" may be recorded first: it implies the seat
	const reached = status === "CONFIRMED" ? LAST : timeOf("PAYMENT_COMPLETED") ? 2 : timeOf("SEAT_RESERVED") ? 1 : 0
	const failure = status === "CANCELLED" ? failureOf(enrollment.reasonCode, reached) : null

	const stops = STATIONS.map(({ label, type }, index): Stop => {
		if (failure !== null && index === failure.at) {
			return { label: failure.label, state: "failed", at: null }
		}
		const passed = failure === null ? index <= reached : index < failure.at
		return { label, state: passed ? "passed" : "ahead", at: passed ? timeOf(type) : null }
	})
	const moving = status === "PENDING"
	return { stops, moving, position: failure ? failure.at / LAST : moving ? (reached + 0.5) / LAST : 1 }
}

/** The station where the saga stopped. From the reason, which every cancelled enrollment has, even the oldest ones. */
function failureOf(reasonCode: string | null, reached: number): { at: number; label: string } {
	if (reasonCode !== null && SEAT_REASONS.includes(reasonCode)) {
		return { at: 1, label: "No seat" }
	}
	if (reasonCode === null || reasonCode === CANCELLED_BY_ADMIN) {
		return { at: reached + 1, label: "Cancelled" }
	}
	return { at: 2, label: "Payment failed" }
}
