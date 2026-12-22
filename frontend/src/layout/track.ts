export type Point = [x: number, y: number]

export type Track = {
	/** The `d` of the SVG path. */
	d: string
	/** Length along the path from its start to each of the given points; the last one is the whole length. */
	distances: number[]
}

/**
 * Draws a line through the points, with every corner rounded to the same radius, as on a transit map. The distances are
 * exact at the ends and where the line runs straight through a point, so that is where stations belong.
 */
export function trackThrough(points: Point[], radius: number): Track {
	const commands = [`M${at(points[0])}`]
	const distances = [0]
	let travelled = 0
	for (let i = 1; i < points.length; i++) {
		const [previous, corner, next] = [points[i - 1], points[i], points[i + 1]]
		travelled += Math.hypot(corner[0] - previous[0], corner[1] - previous[1])
		distances.push(travelled)
		const turn = next ? turnAt(previous, corner, next) : 0
		if (turn === 0) {
			commands.push(`L${at(corner)}`)
			continue
		}
		// The arc leaves the first side and joins the second one at this distance from the corner
		const cut = radius * Math.tan(Math.abs(turn) / 2)
		commands.push(
			`L${at(towards(corner, previous, cut))}`,
			`A${radius} ${radius} 0 0 ${turn > 0 ? 1 : 0} ${at(towards(corner, next, cut))}`,
		)
		travelled -= 2 * cut - radius * Math.abs(turn) // the arc is shorter than going around the corner
	}
	return { d: commands.join(""), distances }
}

/** The angle the line turns by at the corner, in radians: positive to the right on screen, 0 when straight on. */
function turnAt(previous: Point, corner: Point, next: Point): number {
	const [ax, ay] = [corner[0] - previous[0], corner[1] - previous[1]]
	const [bx, by] = [next[0] - corner[0], next[1] - corner[1]]
	return Math.atan2(ax * by - ay * bx, ax * bx + ay * by)
}

function towards(from: Point, to: Point, distance: number): Point {
	const ratio = distance / Math.hypot(to[0] - from[0], to[1] - from[1])
	return [from[0] + (to[0] - from[0]) * ratio, from[1] + (to[1] - from[1]) * ratio]
}

function at([x, y]: Point): string {
	return `${round(x)} ${round(y)}`
}

function round(value: number): number {
	return Math.round(value * 100) / 100
}
