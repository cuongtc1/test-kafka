import { describe, expect, it } from "vitest"
import { seatStatus } from "./seats"

describe("seatStatus", () => {
	it("says how many seats are left", () => {
		expect(seatStatus(30)).toEqual({ kind: "open", label: "30 seats left" })
		expect(seatStatus(4)).toEqual({ kind: "open", label: "4 seats left" })
	})

	it("warns from 3 seats left", () => {
		expect(seatStatus(3)).toEqual({ kind: "almostFull", label: "Almost full: 3 seats left" })
		expect(seatStatus(1)).toEqual({ kind: "almostFull", label: "Almost full: 1 seat left" })
	})

	it("says full at 0", () => {
		expect(seatStatus(0)).toEqual({ kind: "full", label: "Full" })
	})
})
