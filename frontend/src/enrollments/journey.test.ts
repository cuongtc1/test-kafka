import { describe, expect, it } from "vitest"
import { journeyOf } from "./journey"
import type { EnrollmentStatus, SagaEventType } from "./types"

function journey(status: EnrollmentStatus, types: SagaEventType[], reasonCode: string | null = null) {
	const steps = types.map((type, i) => ({ type, occurredAt: `2026-12-22T08:00:0${i}Z` }))
	return journeyOf({ status, reasonCode, steps })
}

const states = ({ stops }: ReturnType<typeof journeyOf>) => stops.map((stop) => stop.state)

describe("journeyOf", () => {
	it("moves the train on with each saga event", () => {
		const requested = journey("PENDING", ["ENROLLMENT_REQUESTED"])
		const seated = journey("PENDING", ["ENROLLMENT_REQUESTED", "SEAT_RESERVED"])
		const paid = journey("PENDING", ["ENROLLMENT_REQUESTED", "SEAT_RESERVED", "PAYMENT_COMPLETED"])

		expect(states(requested)).toEqual(["passed", "ahead", "ahead", "ahead"])
		expect(states(seated)).toEqual(["passed", "passed", "ahead", "ahead"])
		expect(states(paid)).toEqual(["passed", "passed", "passed", "ahead"])
		expect([requested, seated, paid].map((j) => j.position)).toEqual([0.5 / 3, 1.5 / 3, 2.5 / 3])
		expect(seated.moving).toBe(true)
		expect(seated.stops[1].at).toBe("2026-12-22T08:00:01Z")
	})

	it("takes the seat as reserved when the payment is recorded first", () => {
		expect(states(journey("PENDING", ["ENROLLMENT_REQUESTED", "PAYMENT_COMPLETED"]))[1]).toBe("passed")
	})

	it("arrives when the enrollment is confirmed, even without recorded steps", () => {
		const arrived = journey("CONFIRMED", ["ENROLLMENT_REQUESTED", "ENROLLMENT_CONFIRMED"])
		expect(states(arrived)).toEqual(["passed", "passed", "passed", "passed"])
		expect(arrived.stops[1].at).toBeNull()
		expect(arrived).toMatchObject({ position: 1, moving: false })
	})

	it("stops where the saga failed", () => {
		const noSeat = journey("CANCELLED", ["ENROLLMENT_REQUESTED", "SEAT_REJECTED"], "saga.error.seatUnavailable")
		const unpaid = journey("CANCELLED", ["ENROLLMENT_REQUESTED"], "saga.error.cardExpired")

		expect(states(noSeat)).toEqual(["passed", "failed", "ahead", "ahead"])
		expect(noSeat.stops[1].label).toBe("No seat")
		expect(states(unpaid)).toEqual(["passed", "passed", "failed", "ahead"])
		expect(unpaid.position).toBeCloseTo(2 / 3)
	})

	it("ignores the answers that arrive after an admin cancelled", () => {
		const cancelled = journey(
			"CANCELLED",
			["ENROLLMENT_REQUESTED", "SEAT_RESERVED", "ENROLLMENT_CANCELLED", "PAYMENT_COMPLETED"],
			"saga.error.cancelledByAdmin",
		)
		expect(states(cancelled)).toEqual(["passed", "passed", "failed", "ahead"])
		expect(cancelled.stops[2].label).toBe("Cancelled")
	})
})
