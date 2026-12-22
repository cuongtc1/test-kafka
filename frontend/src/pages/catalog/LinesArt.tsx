import { lineColor, type Line } from "@/courses/lines"
import { Rail } from "@/layout/TransitMap"
import { trackThrough } from "@/layout/track"
import { cn } from "@/lib/utils"

const GAP = 24
/** From the outside of the curve to the inside: each line turns a little later, and tighter, than the one before. */
const LINES = (["programming", "data", "design", "business"] as const).map((line, i) => ({
	line,
	track: trackThrough(
		[
			[900, 50 + i * GAP],
			[120 + i * GAP, 50 + i * GAP],
			[120 + i * GAP, 400],
		],
		120 - i * GAP,
	),
}))

/** Decoration of the catalog banner: the four topic lines side by side. With a line selected, the others fade. */
export function LinesArt({ selected, className }: { selected: Line | null; className?: string }) {
	return (
		<svg
			viewBox="0 0 520 240"
			preserveAspectRatio="xMaxYMid slice"
			aria-hidden
			className={cn("pointer-events-none fill-none", className)}
		>
			{LINES.map(({ line, track }) => (
				<g
					key={line}
					style={lineColor(line)}
					className={cn(
						"transition-opacity duration-500",
						selected !== null && selected !== line && "opacity-20",
					)}
				>
					<Rail d={track.d} className="stroke-(--line)" />
				</g>
			))}
			{/* An interchange across all four lines */}
			<rect
				x="368"
				y="36"
				width="28"
				height={3 * GAP + 28}
				rx="14"
				className="fill-card stroke-foreground"
				strokeWidth="6"
			/>
		</svg>
	)
}
