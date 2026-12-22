import { ArrowLeft, CalendarCheck, CalendarDays, Clock, UserRound } from "lucide-react"
import type { ReactNode } from "react"
import { Link, useLocation, useParams } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { SeatBadge } from "@/courses/SeatBadge"
import type { CourseDetail } from "@/courses/types"
import { formatDate, formatPrice, weeksBetween } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"
import { EnrollPanel } from "./EnrollPanel"
import { StationSign } from "./StationSign"

/** SCR04: one published course. A draft or unknown id answers 404 (the backend's "not found" message). */
export function CourseDetailPage() {
	const { id = "" } = useParams()
	const from = (useLocation().state as { from?: string } | null)?.from ?? ""
	const course = useApiGet<CourseDetail>(`/api/courses/${encodeURIComponent(id)}`)
	const back = (
		<Button variant="ghost" asChild className="self-start">
			<Link to={`/courses${from}`}>
				<ArrowLeft data-icon="inline-start" />
				Back to the catalog
			</Link>
		</Button>
	)

	if (course.error) {
		return (
			<div className="flex flex-col gap-4">
				{back}
				<LoadError error={course.error} onRetry={course.reload} />
			</div>
		)
	}
	if (course.data === undefined) {
		return (
			<div className="flex flex-col gap-4">
				{back}
				<Skeleton className="h-72 rounded-2xl" />
			</div>
		)
	}
	const c = course.data
	return (
		<div className="flex flex-col gap-6">
			{back}
			<StationSign course={c} from={from} />
			<div className="grid gap-6 lg:grid-cols-[1fr_24rem]">
				<article className="flex flex-col gap-6 rounded-2xl border bg-card p-6 text-card-foreground md:p-8">
					<p className="text-lg leading-relaxed whitespace-pre-line">{c.description}</p>
					<dl className="mt-auto grid gap-5 border-t-2 border-dashed pt-6 sm:grid-cols-2">
						<Fact icon={<UserRound />} term="Instructor">
							{c.instructor}
						</Fact>
						<Fact icon={<Clock />} term="Duration">
							{weeksBetween(c.startsOn, c.endsOn)} weeks
						</Fact>
						<Fact icon={<CalendarDays />} term="Starts">
							{formatDate(c.startsOn)}
						</Fact>
						<Fact icon={<CalendarCheck />} term="Ends">
							{formatDate(c.endsOn)}
						</Fact>
					</dl>
				</article>

				<aside className="flex flex-col gap-5 self-start rounded-2xl border bg-card p-6 text-card-foreground">
					<div className="flex items-center justify-between gap-3">
						<p className="font-heading text-3xl font-bold">{formatPrice(c.price)}</p>
						<SeatBadge seatsLeft={c.seatsLeft} />
					</div>
					<Seats seatsLeft={c.seatsLeft} totalSeats={c.totalSeats} />
					<EnrollPanel
						key={c.id}
						courseId={c.id}
						title={c.title}
						full={c.seatsLeft === 0}
						onSettled={course.reload}
					/>
				</aside>
			</div>
		</div>
	)
}

function Fact({ icon, term, children }: { icon: ReactNode; term: string; children: ReactNode }) {
	return (
		<div className="flex items-center gap-3">
			<span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-accent text-primary [&_svg]:size-5">
				{icon}
			</span>
			<div>
				<dt className="text-sm text-muted-foreground">{term}</dt>
				<dd className="font-semibold">{children}</dd>
			</div>
		</div>
	)
}

/** Seats taken, as text and as a bar. */
function Seats({ seatsLeft, totalSeats }: { seatsLeft: number; totalSeats: number }) {
	const taken = totalSeats - seatsLeft
	return (
		<div className="flex flex-col gap-2">
			<span className="text-sm text-muted-foreground">
				{taken} of {totalSeats} seats taken
			</span>
			<div
				className="h-2 overflow-hidden rounded-full bg-muted"
				role="progressbar"
				aria-label="Seats taken"
				aria-valuemin={0}
				aria-valuemax={totalSeats}
				aria-valuenow={taken}
			>
				<div className="h-full rounded-full bg-primary" style={{ width: `${(taken / totalSeats) * 100}%` }} />
			</div>
		</div>
	)
}
