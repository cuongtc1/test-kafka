import { describe, expect, it } from "vitest"
import {
	formatDate,
	formatDateRange,
	formatInstantDate,
	formatInstantDateTime,
	formatInstantTime,
	formatPrice,
	weeksBetween,
	formatStepTime,
	toIsoDate,
	toLocalDate,
} from "./format"

describe("format", () => {
	it("writes VND without decimals, with dot separators", () => {
		// Intl puts a non-breaking space (U+00A0) before the currency sign: normalize it before comparing
		expect(formatPrice(1500000).replace(/\s/g, " ")).toBe("1.500.000 ₫")
		expect(formatPrice(0).replace(/\s/g, " ")).toBe("0 ₫")
	})

	it("keeps the calendar day of a LocalDate whatever the timezone", () => {
		expect(formatDate("2027-01-11")).toBe("11 Jan 2027")
		expect(formatDateRange("2027-01-11", "2027-03-01")).toBe("11 Jan 2027 - 1 Mar 2027")
	})

	it("shows a moment as a day in the local timezone", () => {
		// Noon UTC is the same day from UTC-11 to UTC+11, wherever the test runs
		expect(formatInstantDate("2026-12-16T12:00:00Z")).toBe("16 Dec 2026")
		expect(formatInstantDate(new Date(2026, 11, 16, 0, 30).toISOString())).toBe("16 Dec 2026")
	})

	it("shows a moment with its local time", () => {
		expect(formatInstantDateTime(new Date(2026, 11, 16, 8, 5).toISOString())).toBe("16 Dec 2026, 08:05")
		expect(formatInstantTime(new Date(2026, 11, 16, 8, 5, 9).toISOString())).toBe("08:05:09")
	})

	it("counts started weeks", () => {
		expect(weeksBetween("2027-01-11", "2027-03-01")).toBe(7)
		expect(weeksBetween("2027-01-11", "2027-01-18")).toBe(1)
		expect(weeksBetween("2027-01-11", "2027-01-11")).toBe(1)
	})

	it("turns a day into a Date and back without shifting it", () => {
		expect(toIsoDate(toLocalDate("2027-01-01"))).toBe("2027-01-01")
		expect(toIsoDate(new Date(2027, 10, 9, 23, 59))).toBe("2027-11-09")
	})

	it("adds the date to a saga step only when it happened on another day", () => {
		const start = new Date(2026, 11, 14, 16, 48, 33).toISOString()
		expect(formatStepTime(new Date(2026, 11, 14, 16, 48, 35).toISOString(), start)).toBe("16:48:35")
		expect(formatStepTime(new Date(2026, 11, 15, 14, 40, 6).toISOString(), start)).toBe("15 Dec 2026, 14:40")
	})
})
