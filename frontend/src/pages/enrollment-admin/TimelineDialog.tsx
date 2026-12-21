import { LoadError } from "@/components/LoadError"
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog"
import { Skeleton } from "@/components/ui/skeleton"
import { arrivedTooLate, stepOf, timeOnTheWay, type EnrollmentDetail, type StepTone } from "@/enrollments/admin"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { message } from "@/i18n/messages"
import { formatInstantDateTime } from "@/lib/format"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"

const DOT: Record<StepTone, string> = {
	neutral: "bg-primary",
	success: "bg-success",
	failure: "bg-destructive",
}

/** The event timeline of one enrollment, oldest first. `enrollmentId` null: closed. */
export function TimelineDialog({
	enrollmentId,
	courseTitle,
	onClose,
}: {
	enrollmentId: string | null
	courseTitle: string | null
	onClose: () => void
}) {
	const detail = useApiGet<EnrollmentDetail>(enrollmentId && `/api/admin/enrollments/${enrollmentId}`)

	return (
		<Dialog open={enrollmentId !== null} onOpenChange={(open) => !open && onClose()}>
			<DialogContent className="sm:max-w-xl">
				<DialogHeader>
					<DialogTitle>Enrollment timeline</DialogTitle>
					<DialogDescription>
						{detail.data
							? `${detail.data.enrollment.studentName ?? "Unknown student"} · ${courseTitle ?? "Course not available"}`
							: "Every saga event of this enrollment, in the order it occurred."}
					</DialogDescription>
				</DialogHeader>
				<Body detail={detail} />
			</DialogContent>
		</Dialog>
	)
}

function Body({ detail }: { detail: ApiGetState<EnrollmentDetail> }) {
	if (detail.error) {
		return <LoadError error={detail.error} onRetry={detail.reload} />
	}
	if (detail.data === undefined) {
		return <Skeleton className="h-64" />
	}
	const { data } = detail
	const { enrollment, timeline } = data
	const rebuilt = timeline.some((entry) => entry.eventId === null)
	return (
		<div className="flex flex-col gap-4">
			<div className="flex flex-wrap items-center gap-2 text-sm">
				<EnrollmentStatusBadge status={enrollment.status} />
				<span className="text-muted-foreground">{enrollment.studentEmail ?? enrollment.studentId}</span>
			</div>
			{timeline.length === 0 ? (
				<p className="text-sm text-muted-foreground">{message("enrollment-admin.info.noEvents")}</p>
			) : (
				<ol className="flex flex-col">
					{timeline.map((entry, index) => {
						const step = stepOf(entry.type)
						const onTheWay = timeOnTheWay(entry)
						return (
							<li key={entry.eventId ?? `${entry.type}-${index}`} className="flex gap-3">
								<div className="flex flex-col items-center">
									<span className={cn("mt-1.5 size-2.5 shrink-0 rounded-full", DOT[step.tone])} />
									{index < timeline.length - 1 && <span className="w-px flex-1 bg-border" />}
								</div>
								<div className="flex flex-1 flex-col gap-0.5 pb-4">
									<div className="flex flex-wrap items-baseline justify-between gap-x-3">
										<span className="font-medium">{step.label}</span>
										<span className="text-xs text-muted-foreground tabular-nums">
											{formatInstantDateTime(entry.occurredAt)}
										</span>
									</div>
									<span className="text-xs text-muted-foreground">
										{step.source}
										{onTheWay && ` · recorded ${onTheWay} later`}
									</span>
									{entry.reason && <span className="text-sm text-destructive">{entry.reason}</span>}
									{arrivedTooLate(entry, data) && (
										<span className="text-sm text-muted-foreground">
											{message("enrollment-admin.info.tooLate")}
										</span>
									)}
								</div>
							</li>
						)
					})}
				</ol>
			)}
			{rebuilt && <p className="text-xs text-muted-foreground">{message("enrollment-admin.info.rebuilt")}</p>}
		</div>
	)
}
