import { CircleSlash, Sparkles, Users } from "lucide-react"
import { Badge } from "@/components/ui/badge"
import { seatStatus } from "./seats"

const LOOK = {
	full: { className: "bg-muted text-muted-foreground", Icon: CircleSlash },
	almostFull: { className: "bg-highlight text-highlight-foreground", Icon: Sparkles },
	open: { className: "bg-secondary text-secondary-foreground", Icon: Users },
}

/** Seats left as text plus an icon; the color only adds to it. */
export function SeatBadge({ seatsLeft }: { seatsLeft: number }) {
	const { kind, label } = seatStatus(seatsLeft)
	const { className, Icon } = LOOK[kind]
	return (
		<Badge className={className}>
			<Icon data-icon="inline-start" />
			{label}
		</Badge>
	)
}
