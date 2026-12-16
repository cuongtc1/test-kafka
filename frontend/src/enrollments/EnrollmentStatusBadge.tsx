import { CircleCheck, CircleX, LoaderCircle } from "lucide-react"
import { Badge } from "@/components/ui/badge"
import type { EnrollmentStatus } from "./types"

const LOOK = {
	PENDING: { label: "Processing", className: "bg-warning text-warning-foreground", Icon: LoaderCircle, spin: true },
	CONFIRMED: { label: "Enrolled", className: "bg-success text-success-foreground", Icon: CircleCheck, spin: false },
	CANCELLED: {
		label: "Cancelled",
		className: "bg-destructive/10 text-destructive",
		Icon: CircleX,
		spin: false,
	},
} satisfies Record<EnrollmentStatus, unknown>

/** An enrollment status as text plus an icon; the color only adds to it. The pending icon turns while the saga runs. */
export function EnrollmentStatusBadge({ status }: { status: EnrollmentStatus }) {
	const { label, className, Icon, spin } = LOOK[status]
	return (
		<Badge className={className}>
			<Icon data-icon="inline-start" className={spin ? "animate-spin motion-reduce:animate-none" : undefined} />
			{label}
		</Badge>
	)
}
