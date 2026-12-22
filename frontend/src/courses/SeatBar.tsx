import { cn } from "@/lib/utils"

/** Seats taken as a bar. Always next to the numbers in text. */
export function SeatBar({ taken, total, className }: { taken: number; total: number; className?: string }) {
	return (
		<div
			className={cn("h-2 overflow-hidden rounded-full bg-input", className)}
			role="progressbar"
			aria-label="Seats taken"
			aria-valuemin={0}
			aria-valuemax={total}
			aria-valuenow={taken}
		>
			<div className="h-full rounded-full bg-primary" style={{ width: `${(taken / total) * 100}%` }} />
		</div>
	)
}
