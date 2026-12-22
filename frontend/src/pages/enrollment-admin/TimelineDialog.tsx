import { LoadError } from "@/components/LoadError"
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog"
import { Skeleton } from "@/components/ui/skeleton"
import { arrivedTooLate, stepOf, timeOnTheWay, type EnrollmentDetail, type StepTone } from "@/enrollments/admin"
import { StationDot } from "@/enrollments/StationDot"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { message } from "@/i18n/messages"
import { formatInstantDateTime, formatStepTime } from "@/lib/format"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"

const LOOK: Record<StepTone, "passed" | "arrived" | "failed"> = {
	neutral: "passed",
	success: "arrived",
	failure: "failed",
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
					<DialogTitle className="text-2xl font-bold">Enrollment timeline</DialogTitle>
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
				<span className="text-muted-foreground">
					{enrollment.studentEmail ?? enrollment.studentId} · requested{" "}
					{formatInstantDateTime(enrollment.createdAt)}
				</span>
			</div>
			{timeline.length === 0 ? (
				<p className="text-sm text-muted-foreground">{message("enrollment-admin.info.noEvents")}</p>
			) : (
				<ol className="flex flex-col">
					{timeline.map((entry, index) => {
						const step = stepOf(entry.type)
						const onTheWay = timeOnTheWay(entry)
						return (
							<li key={entry.eventId ?? `${entry.type}-${index}`} className="flex gap-4">
								<div className="flex flex-col items-center">
									<StationDot look={LOOK[step.tone]} />
									{index < timeline.length - 1 && <span className="w-1.5 flex-1 bg-primary" />}
								</div>
								<div className="flex flex-1 flex-col gap-0.5 pb-6">
									<div className="flex flex-wrap items-baseline justify-between gap-x-3">
										<span className="font-heading text-lg leading-6 font-bold">{step.label}</span>
										<span className="text-sm text-muted-foreground tabular-nums">
											{formatStepTime(entry.occurredAt, enrollment.createdAt)}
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
