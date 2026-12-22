import { cn } from "@/lib/utils"
import { lineColor, lineOf } from "./lines"

/** A topic as a line of the map: a piece of its track, then its name. The color never stands alone. */
export function LineName({ topicName, className }: { topicName: string; className?: string }) {
	return (
		<span
			className={cn("inline-flex items-center gap-2 text-sm font-semibold", className)}
			style={lineColor(lineOf(topicName))}
		>
			<LineMark />
			{topicName}
		</span>
	)
}

function LineMark() {
	return (
		<span className="flex h-2 w-6 shrink-0 items-center justify-center rounded-full bg-(--line)" aria-hidden>
			<span className="size-3 rounded-full border-2 border-(--line) bg-card" />
		</span>
	)
}
