import { describe, expect, it } from "vitest"
import {
	adminEnrollmentsApiPath,
	arrivedTooLate,
	readEnrollmentQuery,
	stepOf,
	timeOnTheWay,
	toSearchParams,
	type AdminEnrollment,
	type TimelineEntry,
} from "./admin"

function entry(eventId: string | null, occurredAt: string, recordedAt: string): TimelineEntry {
	return { eventId, type: "SEAT_RESERVED", reasonCode: null, reason: null, occurredAt, recordedAt }
}

describe("readEnrollmentQuery", () => {
	it("reads the filters and ignores unknown values", () => {
		const query = readEnrollmentQuery(new URLSearchParams("student=%20binh%20&course=c1&status=CANCELLED&page=3"))
		expect(query).toEqual({ student: "binh", courseId: "c1", status: "CANCELLED", page: 3 })
		expect(readEnrollmentQuery(new URLSearchParams("status=LOST&page=-1"))).toEqual({
			student: "",
			courseId: null,
			status: null,
			page: 1,
		})
	})

	it("round-trips through the URL without empty parameters", () => {
		const query = { student: "an", courseId: null, status: "PENDING" as const, page: 1 }
		expect(toSearchParams(query).toString()).toBe("student=an&status=PENDING")
		expect(readEnrollmentQuery(toSearchParams(query))).toEqual(query)
	})
})

describe("adminEnrollmentsApiPath", () => {
	it("sends a 0-based page and the API names of the filters", () => {
		expect(adminEnrollmentsApiPath({ student: "", courseId: null, status: null, page: 1 })).toBe(
			"/api/admin/enrollments?page=0",
		)
		expect(adminEnrollmentsApiPath({ student: "a b", courseId: "c1", status: "CONFIRMED", page: 2 })).toBe(
			"/api/admin/enrollments?page=1&student=a+b&courseId=c1&status=CONFIRMED",
		)
	})
})

describe("timeOnTheWay", () => {
	it("shows milliseconds under a second, then seconds", () => {
		expect(timeOnTheWay(entry("e1", "2026-12-18T08:00:00.000Z", "2026-12-18T08:00:00.284Z"))).toBe("284 ms")
		expect(timeOnTheWay(entry("e1", "2026-12-18T08:00:00Z", "2026-12-18T08:00:02.5Z"))).toBe("2.5 s")
	})

	it("has nothing to say for a rebuilt step", () => {
		expect(timeOnTheWay(entry(null, "2026-12-18T08:00:00Z", "2026-12-18T08:00:00Z"))).toBeNull()
	})
})

describe("arrivedTooLate", () => {
	// Paid at :01, cancelled at :02, and the payment was read only at :05
	const paid = entry("e1", "2026-12-18T08:00:01Z", "2026-12-18T08:00:05Z")
	const cancelled: TimelineEntry = {
		...entry("e2", "2026-12-18T08:00:02Z", "2026-12-18T08:00:02Z"),
		type: "ENROLLMENT_CANCELLED",
	}
	const timeline = [paid, cancelled]
	const withReason = (reasonCode: string) => ({ enrollment: { reasonCode } as AdminEnrollment, timeline })

	it("goes by when the answer was recorded, not when it occurred", () => {
		expect(arrivedTooLate(paid, withReason("saga.error.cancelledByAdmin"))).toBe(true)
		expect(arrivedTooLate(cancelled, withReason("saga.error.cancelledByAdmin"))).toBe(false)
	})

	it("only concerns a manual cancellation", () => {
		expect(arrivedTooLate(paid, withReason("saga.error.cardExpired"))).toBe(false)
	})
})

describe("stepOf", () => {
	it("labels known events and still shows an unknown one", () => {
		expect(stepOf("PAYMENT_FAILED")).toEqual({
			label: "Payment failed",
			source: "payment-service",
			tone: "failure",
		})
		expect(stepOf("REFUND_ISSUED").label).toBe("REFUND_ISSUED")
	})
})
