import { Check, X } from "lucide-react"
import { cn } from "@/lib/utils"

const LOOK = {
	passed: "border-primary bg-card",
	ahead: "border-input bg-card",
	arrived: "border-success bg-success text-success-foreground",
	failed: "border-destructive bg-destructive text-destructive-foreground",
}

/** A station of the saga: open while it is on the way, a check at the end, a cross where it failed. */
export function StationDot({ look }: { look: keyof typeof LOOK }) {
	return (
		<span
			className={cn(
				"relative flex size-6 shrink-0 items-center justify-center rounded-full border-4 transition-colors duration-500 [&_svg]:size-3.5",
				LOOK[look],
			)}
			aria-hidden
		>
			{look === "arrived" && <Check strokeWidth={4} />}
			{look === "failed" && <X strokeWidth={4} />}
		</span>
	)
}
