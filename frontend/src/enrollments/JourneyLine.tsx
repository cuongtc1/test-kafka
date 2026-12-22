import { Check, X } from "lucide-react"
import { formatInstantDate, formatInstantDateTime, formatInstantTime } from "@/lib/format"
import { cn } from "@/lib/utils"
import { journeyOf, type Stop } from "./journey"
import type { MyEnrollment } from "./types"
import "./journey.css"

const SPOKEN = { passed: "done", ahead: "not reached yet", failed: "stopped here" }

/** The saga of one enrollment as four stations; a train runs between them until it is confirmed or cancelled. */
export function JourneyLine({ enrollment, className }: { enrollment: MyEnrollment; className?: string }) {
	const { stops, position, moving } = journeyOf(enrollment)
	return (
		<div className={cn("relative", className)}>
			{/* From the middle of the first column to the middle of the fourth */}
			<div className="absolute top-3 right-[12.5%] left-[12.5%] h-1.5 -translate-y-1/2 bg-input" aria-hidden>
				<div
					className="h-full bg-primary transition-[width] duration-1000 motion-reduce:transition-none"
					style={{ width: `${position * 100}%` }}
				/>
				<div
					className={cn(
						"absolute top-1/2 z-10 -translate-x-1/2 -translate-y-1/2 transition-[left,opacity] duration-1000 motion-reduce:transition-none",
						!moving && "opacity-0 delay-500",
					)}
					style={{ left: `${position * 100}%` }}
				>
					<Train />
				</div>
			</div>
			<ol className="relative grid grid-cols-4">
				{stops.map((stop, index) => (
					<Station
						key={index}
						stop={stop}
						terminus={index === stops.length - 1}
						startedAt={enrollment.createdAt}
					/>
				))}
			</ol>
		</div>
	)
}

function Station({
	stop: { label, state, at },
	terminus,
	startedAt,
}: {
	stop: Stop
	terminus: boolean
	startedAt: string
}) {
	return (
		<li className="flex flex-col items-center gap-1.5 px-0.5 text-center text-xs leading-tight">
			<span
				className={cn(
					"flex size-6 items-center justify-center rounded-full border-4 bg-card transition-colors duration-500 [&_svg]:size-3.5",
					state === "ahead" && "border-input",
					state === "passed" && "border-primary",
					state === "passed" && terminus && "border-success bg-success text-success-foreground",
					state === "failed" && "border-destructive bg-destructive text-destructive-foreground",
				)}
			>
				{state === "failed" ? (
					<X strokeWidth={4} />
				) : (
					state === "passed" && terminus && <Check strokeWidth={4} />
				)}
			</span>
			<span
				className={cn(
					"font-semibold",
					state === "ahead" && "font-normal text-muted-foreground",
					state === "failed" && "text-destructive",
				)}
			>
				{label}
				<span className="sr-only">, {SPOKEN[state]}</span>
			</span>
			{at && <span className="text-[11px] text-muted-foreground tabular-nums">{timeAt(at, startedAt)}</span>}
		</li>
	)
}

/** The time alone, or with its date when the saga had to wait (a service was down) and went on another day. */
function timeAt(at: string, startedAt: string): string {
	return formatInstantDate(at) === formatInstantDate(startedAt) ? formatInstantTime(at) : formatInstantDateTime(at)
}

function Train() {
	return (
		<span className="journey-train flex h-4.5 w-9 items-center justify-center gap-1 rounded-full border-2 border-primary bg-card">
			{[0, 1, 2].map((window) => (
				<span key={window} className="h-1.5 w-1.5 bg-primary" />
			))}
		</span>
	)
}
