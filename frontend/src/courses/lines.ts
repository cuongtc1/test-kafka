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

/** Whole class names, because Tailwind only generates the classes it can read in the source. */
export const LINE_STROKE: Record<Line, string> = {
	programming: "stroke-line-programming",
	data: "stroke-line-data",
	design: "stroke-line-design",
	business: "stroke-line-business",
	other: "stroke-line-other",
}
