import { describe, expect, it } from "vitest"
import { trackThrough } from "./track"

describe("trackThrough", () => {
	it("draws a straight line through a station without an arc", () => {
		const track = trackThrough(
			[
				[0, 0],
				[30, 0],
				[100, 0],
			],
			20,
		)
		expect(track.d).toBe("M0 0L30 0L100 0")
		expect(track.distances).toEqual([0, 30, 100])
	})

	it("rounds a right turn and measures the arc instead of the corner", () => {
		const track = trackThrough(
			[
				[0, 0],
				[100, 0],
				[100, 100],
			],
			20,
		)
		expect(track.d).toBe("M0 0L80 0A20 20 0 0 1 100 20L100 100")
		expect(track.distances[2]).toBeCloseTo(80 + 10 * Math.PI + 80)
	})

	it("sweeps the other way on a left turn", () => {
		const track = trackThrough(
			[
				[0, 0],
				[100, 0],
				[100, -100],
			],
			20,
		)
		expect(track.d).toBe("M0 0L80 0A20 20 0 0 0 100 -20L100 -100")
	})
})
