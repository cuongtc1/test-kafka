import { describe, expect, it } from "vitest"
import { dailyPath, formatPercent, plural, seatUsage, shortDay, statsPath } from "./dashboard"

describe("dashboard", () => {
	it("sends the period and the time zone, encoded", () => {
		expect(statsPath("WEEK", "Asia/Ho_Chi_Minh")).toBe(
			"/api/admin/dashboard/enrollments?period=WEEK&zone=Asia%2FHo_Chi_Minh",
		)
		expect(dailyPath("UTC")).toBe("/api/admin/dashboard/enrollments/daily?zone=UTC")
	})

	it("shows the success rate as a whole percent, or a dash", () => {
		expect(formatPercent(0.8)).toBe("80%")
		expect(formatPercent(2 / 3)).toBe("67%")
		expect(formatPercent(null)).toBe("-")
	})

	it("computes the share of seats taken", () => {
		const stats = { published: 2, drafts: 0, unpublished: 0, reservedSeats: 15, totalSeats: 60 }
		expect(seatUsage(stats)).toBe(0.25)
		expect(seatUsage({ ...stats, reservedSeats: 0, totalSeats: 0 })).toBe(0)
	})

	it("writes a count with its word, singular for one", () => {
		expect(plural(1, "draft")).toBe("1 draft")
		expect(plural(0, "draft")).toBe("0 drafts")
	})

	it("names a calendar day without shifting it", () => {
		expect(shortDay("2026-12-01")).toBe("1 Dec")
	})
})
