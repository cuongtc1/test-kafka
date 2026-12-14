import { describe, expect, it } from "vitest"
import { formatDate, formatDateRange, formatPrice, weeksBetween } from "./format"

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

	it("counts started weeks", () => {
		expect(weeksBetween("2027-01-11", "2027-03-01")).toBe(7)
		expect(weeksBetween("2027-01-11", "2027-01-18")).toBe(1)
		expect(weeksBetween("2027-01-11", "2027-01-11")).toBe(1)
	})
})
