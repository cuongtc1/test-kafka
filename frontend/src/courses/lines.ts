import type { CSSProperties } from "react"

export type Line = "programming" | "data" | "design" | "business" | "other"

const LINE_OF_TOPIC: Record<string, Line> = {
	Programming: "programming",
	Data: "data",
	Design: "design",
	Business: "business",
}

/** Every course topic is a line of the transit map (docs/rules/ui-theme.md). An unknown topic runs on the grey line. */
export function lineOf(topicName: string): Line {
	return Object.hasOwn(LINE_OF_TOPIC, topicName) ? LINE_OF_TOPIC[topicName] : "other"
}

/** Sets `--line` for an element and everything inside it, which then uses `bg-(--line)`, `stroke-(--line)`... */
export function lineColor(line: Line): CSSProperties {
	return { "--line": `var(--line-${line})` } as CSSProperties
}

/** The courses just before and after this one on its line, in the order given (the catalog's: soonest start first). */
export function neighbours<T extends { id: string }>(line: readonly T[], id: string): { previous?: T; next?: T } {
	const index = line.findIndex((course) => course.id === id)
	return index < 0 ? {} : { previous: line[index - 1], next: line[index + 1] }
}
