import type { ReactNode } from "react"
import { LoadError } from "@/components/LoadError"
import { Skeleton } from "@/components/ui/skeleton"
import {
	type CourseStats,
	type EnrollmentStats,
	formatPercent,
	type Period,
	PERIODS,
	plural,
	seatUsage,
	statsPath,
} from "@/dashboard/dashboard"
import { message } from "@/i18n/messages"
import type { ApiGetState } from "@/lib/useApiGet"
import { useApiGet } from "@/lib/useApiGet"

/** The four figures on top of SCR07, as an indicator board. Courses and seats are current; enrollments follow the chosen period. */
export function StatCards({ period, zone }: { period: Period; zone: string }) {
	const courses = useApiGet<CourseStats>("/api/admin/dashboard/courses")
	const enrollments = useApiGet<EnrollmentStats>(statsPath(period, zone))
	const periodLabel = PERIODS.find((p) => p.value === period)?.label ?? ""

	return (
		<div className="grid gap-px overflow-hidden rounded-2xl bg-primary-foreground/25 text-primary-foreground sm:grid-cols-2 xl:grid-cols-4">
			<StatCard title="Published courses" state={courses}>
				{(c) => (
					<Figure
						value={c.published}
						detail={`${plural(c.drafts, "draft")} · ${c.unpublished} unpublished`}
					/>
				)}
			</StatCard>
			<StatCard title="Seats taken" state={courses}>
				{(c) => (
					<Figure
						value={formatPercent(seatUsage(c))}
						detail={`${c.reservedSeats} of ${c.totalSeats} seats in published courses`}
					/>
				)}
			</StatCard>
			<StatCard title={`Enrollments · ${periodLabel}`} state={enrollments}>
				{(e) => (
					<Figure
						value={e.total}
						detail={`${e.confirmed} confirmed · ${e.cancelled} cancelled · ${e.pending} pending`}
					/>
				)}
			</StatCard>
			<StatCard title={`Success rate · ${periodLabel}`} state={enrollments}>
				{(e) => (
					<Figure
						value={formatPercent(e.successRate)}
						detail={
							e.successRate === null
								? message("dashboard.info.noFinishedEnrollments")
								: `${e.confirmed} of ${e.confirmed + e.cancelled} finished enrollments confirmed`
						}
					/>
				)}
			</StatCard>
		</div>
	)
}

function StatCard<T>({
	title,
	state,
	children,
}: {
	title: string
	state: ApiGetState<T>
	children: (data: T) => ReactNode
}) {
	return (
		<section className="flex flex-col gap-3 bg-primary p-5 md:p-6">
			<h2 className="text-sm text-primary-foreground/80">{title}</h2>
			{state.data !== undefined ? (
				children(state.data)
			) : state.error ? (
				<LoadError error={state.error} onRetry={state.reload} />
			) : (
				<Skeleton className="h-20 bg-primary-foreground/15" />
			)}
		</section>
	)
}

function Figure({ value, detail }: { value: ReactNode; detail: string }) {
	return (
		<div className="flex flex-col gap-2">
			<p className="font-heading text-5xl leading-none font-bold text-brand tabular-nums">{value}</p>
			<p className="text-sm text-primary-foreground/80">{detail}</p>
		</div>
	)
}
