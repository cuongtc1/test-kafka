import { describe, expect, it } from "vitest"
import { hasPending, summariesPath } from "./enrollments"
import type { EnrollmentStatus, MyEnrollment } from "./types"

function enrollment(courseId: string, status: EnrollmentStatus = "CONFIRMED"): MyEnrollment {
	return {
		id: `e-${courseId}-${status}`,
		courseId,
		status,
		reasonCode: null,
		reason: null,
		createdAt: "2026-12-16T08:00:00Z",
		updatedAt: "2026-12-16T08:00:03Z",
		steps: [],
	}
}

describe("hasPending", () => {
	it("keeps polling while one enrollment waits for the saga", () => {
		expect(hasPending([enrollment("a"), enrollment("b", "PENDING")])).toBe(true)
	})

	it("stops once every enrollment is confirmed or cancelled, or before the first answer", () => {
		expect(hasPending([enrollment("a"), enrollment("b", "CANCELLED")])).toBe(false)
		expect(hasPending([])).toBe(false)
		expect(hasPending(undefined)).toBe(false)
	})
})

describe("summariesPath", () => {
	it("asks for each course once, in a stable order", () => {
		const path = summariesPath([enrollment("c2", "PENDING"), enrollment("c1"), enrollment("c2", "CANCELLED")])

		expect(path).toBe("/api/courses/summaries?ids=c1,c2")
		expect(summariesPath([enrollment("c1"), enrollment("c2")])).toBe(path)
	})

	it("asks nothing without enrollments", () => {
		expect(summariesPath([])).toBeNull()
		expect(summariesPath(undefined)).toBeNull()
	})
})
