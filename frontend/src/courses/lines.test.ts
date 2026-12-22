import { describe, expect, it } from "vitest"
import { LINE_STROKE, lineOf } from "./lines"

describe("lineOf", () => {
	it("gives every seeded topic its own line", () => {
		const lines = ["Programming", "Data", "Design", "Business"].map(lineOf)
		expect(lines).toEqual(["programming", "data", "design", "business"])
		expect(new Set(lines.map((line) => LINE_STROKE[line])).size).toBe(4)
	})

	it("puts an unknown topic on the grey line", () => {
		expect(lineOf("Cooking")).toBe("other")
		expect(lineOf("constructor")).toBe("other")
	})
})
