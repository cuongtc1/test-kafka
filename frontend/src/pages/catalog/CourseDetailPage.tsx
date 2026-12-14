import { ArrowLeft, CalendarDays, Clock, UserRound } from "lucide-react"
import type { ReactNode } from "react"
import { Link, useLocation, useParams } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { SeatBadge } from "@/courses/SeatBadge"
import type { CourseDetail } from "@/courses/types"
import { formatDate, formatPrice, weeksBetween } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"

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
				<Skeleton className="h-72 rounded-xl" />
			</div>
		)
	}
	const c = course.data
	return (
		<div className="flex flex-col gap-4">
			{back}
			<div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
				<article className="flex flex-col gap-4 rounded-xl border bg-card p-6 text-card-foreground">
					<Badge variant="secondary">{c.topicName}</Badge>
					<h1 className="font-heading text-3xl font-semibold">{c.title}</h1>
					<p className="flex items-center gap-2 text-muted-foreground">
						<UserRound className="size-4" />
						{c.instructor}
					</p>
					<p className="leading-relaxed whitespace-pre-line">{c.description}</p>
				</article>

				<aside className="flex flex-col gap-4 self-start rounded-xl border bg-card p-6 text-card-foreground">
					<p className="font-heading text-2xl font-semibold">{formatPrice(c.price)}</p>
					<dl className="flex flex-col gap-3 text-sm">
						<Fact icon={<CalendarDays />} term="Starts">
							{formatDate(c.startsOn)}
						</Fact>
						<Fact icon={<CalendarDays />} term="Ends">
							{formatDate(c.endsOn)}
						</Fact>
						<Fact icon={<Clock />} term="Duration">
							{weeksBetween(c.startsOn, c.endsOn)} weeks
						</Fact>
					</dl>
					<Seats seatsLeft={c.seatsLeft} totalSeats={c.totalSeats} />
					{/* SCR04 shows the enrollment status here once the student has enrolled (plan step 5.6) */}
					<Button size="lg" disabled>
						{c.seatsLeft > 0 ? "Enroll" : "Full"}
					</Button>
					<p className="text-xs text-muted-foreground">
						Enrolling opens with the enrollment service (plan step 5.1).
					</p>
				</aside>
			</div>
		</div>
	)
}

function Fact({ icon, term, children }: { icon: ReactNode; term: string; children: ReactNode }) {
	return (
		<div className="flex items-center gap-2 [&_svg]:size-4 [&_svg]:text-muted-foreground">
			{icon}
			<dt className="text-muted-foreground">{term}</dt>
			<dd className="ml-auto font-medium">{children}</dd>
		</div>
	)
}

/** Seats taken as a bar, with the same text badge as the catalog card. */
function Seats({ seatsLeft, totalSeats }: { seatsLeft: number; totalSeats: number }) {
	const taken = totalSeats - seatsLeft
	return (
		<div className="flex flex-col gap-2">
			<SeatBadge seatsLeft={seatsLeft} />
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
