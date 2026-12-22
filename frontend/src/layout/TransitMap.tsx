import type { CSSProperties } from "react"
import { lineColor, type Line } from "@/courses/lines"
import { cn } from "@/lib/utils"
import { trackThrough, type Point } from "./track"
import "./transit-map.css"

const RADIUS = 40
const TRAIN_LENGTH = 96

/**
 * The enrollment line: the saga as a journey. It crosses the whole panel, far beyond the drawing on both sides, so the
 * train comes from outside and leaves to the outside.
 */
const JOURNEY = trackThrough(
	[
		[-500, 470],
		[110, 470],
		[190, 470],
		[290, 370],
		[380, 370],
		[440, 370],
		[540, 270],
		[600, 270],
		[640, 270],
		[710, 200],
		[720, 200],
		[1400, 200],
	],
	20,
)

type Label = { text: string; x: number; y: number; anchor?: "start" | "middle" | "end" }

/** The stations of the journey. `point` is the index in JOURNEY; `arrival` is when the train stops (see the CSS). */
const STOPS: { at: Point; point: number; arrival: number; label: Label }[] = [
	{ at: [110, 470], point: 1, arrival: 0.2, label: { text: "Requested", x: 110, y: 512, anchor: "middle" } },
	{ at: [380, 370], point: 4, arrival: 0.4, label: { text: "Seat reserved", x: 358, y: 344, anchor: "end" } },
	{ at: [600, 270], point: 7, arrival: 0.58, label: { text: "Paid", x: 578, y: 244, anchor: "end" } },
	{ at: [720, 200], point: 10, arrival: 0.74, label: { text: "Enrolled", x: 720, y: 166, anchor: "middle" } },
]

type CourseLine = { line: Line; points: Point[]; name: Label; stations: { at: Point; label: Label }[] }

/** One line per topic; each of them meets the enrollment line at one of its stations. */
const COURSE_LINES: CourseLine[] = [
	{
		line: "business",
		points: [
			[-500, 250],
			[60, 250],
			[110, 300],
			[110, 470],
		],
		name: { text: "Business", x: 0, y: 232 },
		stations: [{ at: [110, 380], label: { text: "Spreadsheets", x: 130, y: 386 } }],
	},
	{
		line: "programming",
		points: [
			[-500, 130],
			[250, 130],
			[380, 260],
			[380, 500],
			[440, 560],
			[1400, 560],
		],
		name: { text: "Programming", x: 0, y: 112 },
		stations: [
			{ at: [220, 130], label: { text: "Java", x: 220, y: 106, anchor: "middle" } },
			{ at: [560, 560], label: { text: "Apache Kafka", x: 560, y: 594, anchor: "middle" } },
		],
	},
	{
		line: "data",
		points: [
			[-500, 560],
			[200, 560],
			[300, 460],
			[520, 460],
			[600, 380],
			[600, 150],
			[660, 90],
			[1400, 90],
		],
		name: { text: "Data", x: 0, y: 594 },
		stations: [
			{ at: [170, 560], label: { text: "SQL", x: 170, y: 594, anchor: "middle" } },
			{ at: [470, 460], label: { text: "Python", x: 470, y: 494, anchor: "middle" } },
			{ at: [740, 90], label: { text: "Streams", x: 740, y: 66, anchor: "middle" } },
		],
	},
	{
		line: "design",
		points: [
			[720, 1200],
			[720, 200],
		],
		name: { text: "Design", x: 740, y: 500 },
		stations: [{ at: [720, 390], label: { text: "UI design", x: 740, y: 396 } }],
	},
]

/** How far the dashes of the train are shifted when its middle is at this distance along the line. */
function trainAt(distance: number): string {
	return `${TRAIN_LENGTH / 2 - distance}px`
}

const TRAIN_POSITIONS = {
	"--train-start": trainAt(0),
	"--train-end": trainAt(JOURNEY.distances[JOURNEY.distances.length - 1]),
	...Object.fromEntries(STOPS.map(({ point }, i) => [`--train-stop-${i + 1}`, trainAt(JOURNEY.distances[point])])),
} as CSSProperties

/** Decoration of the login and sign-up pages: the topic lines, the enrollment line and a train running along it. */
export function TransitMap({ className }: { className?: string }) {
	return (
		<svg
			viewBox="-20 40 860 570"
			aria-hidden
			className={cn("pointer-events-none overflow-visible fill-none font-heading select-none", className)}
			style={TRAIN_POSITIONS}
		>
			{COURSE_LINES.map(({ line, points }) => (
				<g key={line} style={lineColor(line)}>
					<Rail d={trackThrough(points, RADIUS).d} className="stroke-(--line)" />
				</g>
			))}
			<Rail d={JOURNEY.d} className="stroke-primary" wide />

			{COURSE_LINES.map(({ line, name, stations }) => (
				<g key={line}>
					<MapLabel {...name} className="text-[17px] font-bold" />
					{stations.map(({ at: [x, y], label }) => (
						<g key={label.text}>
							<circle cx={x} cy={y} r="8" className="fill-card stroke-foreground" strokeWidth="4" />
							<MapLabel {...label} className="text-[16px] font-semibold" />
						</g>
					))}
				</g>
			))}
			{STOPS.map(({ at: [x, y], arrival, label }) => (
				<g key={label.text}>
					<circle
						cx={x}
						cy={y}
						r="17"
						strokeWidth="5"
						className="transit-arrival stroke-primary"
						style={{ "--arrival": arrival } as CSSProperties}
					/>
					<circle cx={x} cy={y} r="15" className="fill-card stroke-primary" strokeWidth="7" />
					<MapLabel {...label} className="text-[21px] font-bold" />
				</g>
			))}

			<g className="transit-train">
				<path
					d={JOURNEY.d}
					className="stroke-primary"
					strokeWidth="32"
					strokeLinecap="round"
					strokeDasharray="96 9999"
				/>
				<path
					d={JOURNEY.d}
					className="stroke-card"
					strokeWidth="22"
					strokeLinecap="round"
					strokeDasharray="96 9999"
				/>
				{/* Four windows: 4 x 18 + 3 x 8 = the length of the train */}
				<path
					d={JOURNEY.d}
					className="stroke-primary"
					strokeWidth="9"
					strokeDasharray="18 8 18 8 18 8 18 9999"
				/>
			</g>
		</svg>
	)
}

/** A line with the white casing that separates it from the yellow panel and from the lines it crosses. */
export function Rail({ d, className, wide = false }: { d: string; className: string; wide?: boolean }) {
	return (
		<>
			<path d={d} className="stroke-card" strokeWidth={wide ? 24 : 18} />
			<path d={d} className={className} strokeWidth={wide ? 16 : 11} />
		</>
	)
}

/** The yellow outline keeps a label readable where it comes close to a line. */
function MapLabel({ text, x, y, anchor = "start", className }: Label & { className: string }) {
	return (
		<text
			x={x}
			y={y}
			textAnchor={anchor}
			className={cn("fill-brand-foreground stroke-brand [paint-order:stroke]", className)}
			strokeWidth="6"
			strokeLinejoin="round"
		>
			{text}
		</text>
	)
}
