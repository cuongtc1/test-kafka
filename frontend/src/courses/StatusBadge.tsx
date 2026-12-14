import { Eye, EyeOff, FilePen } from "lucide-react"
import { Badge } from "@/components/ui/badge"
import type { CourseStatus } from "./types"

const LOOK = {
	DRAFT: { label: "Draft", className: "bg-muted text-muted-foreground", Icon: FilePen },
	PUBLISHED: { label: "Published", className: "bg-success text-success-foreground", Icon: Eye },
	UNPUBLISHED: { label: "Unpublished", className: "bg-warning text-warning-foreground", Icon: EyeOff },
} satisfies Record<CourseStatus, unknown>

/** A course status as text plus an icon; the color only adds to it. */
export function StatusBadge({ status }: { status: CourseStatus }) {
	const { label, className, Icon } = LOOK[status]
	return (
		<Badge className={className}>
			<Icon data-icon="inline-start" />
			{label}
		</Badge>
	)
}
