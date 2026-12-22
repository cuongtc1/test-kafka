import { describe, expect, it } from "vitest"
import { lineColor, lineOf, neighbours } from "./lines"

describe("lineOf", () => {
	it("gives every seeded topic its own line", () => {
		const lines = ["Programming", "Data", "Design", "Business"].map(lineOf)
		expect(lines).toEqual(["programming", "data", "design", "business"])
		expect(lineColor(lines[1])).toEqual({ "--line": "var(--line-data)" })
	})

	it("puts an unknown topic on the grey line", () => {
		expect(lineOf("Cooking")).toBe("other")
		expect(lineOf("constructor")).toBe("other")
	})
})

describe("neighbours", () => {
	const [java, spring, kafka] = [{ id: "java" }, { id: "spring" }, { id: "kafka" }]
	const line = [java, spring, kafka]

	it("finds the stations before and after", () => {
		expect(neighbours(line, "spring")).toEqual({ previous: java, next: kafka })
	})

	it("has nothing beyond a terminus, nor for a course that is not on the line", () => {
		expect(neighbours(line, "java")).toEqual({ previous: undefined, next: spring })
		expect(neighbours(line, "kafka")).toEqual({ previous: spring, next: undefined })
		expect(neighbours(line, "sql")).toEqual({})
	})
})
