import { CalendarDays, UserRound } from "lucide-react"
import { Link, useLocation } from "react-router"
import { lineColor, lineOf } from "@/courses/lines"
import { SeatBadge } from "@/courses/SeatBadge"
import type { CatalogCourse } from "@/courses/types"
import { formatDate, formatPrice, weeksBetween } from "@/lib/format"

/** One course of the catalog as a ticket: its station on the topic's line, then a stub with the practical facts. */
export function CourseTicket({ course }: { course: CatalogCourse }) {
	const { search } = useLocation()
	return (
		<Link
			to={`/courses/${course.id}`}
			state={{ from: search }} // the detail's "back" link returns to these filters
			style={lineColor(lineOf(course.topicName))}
			className="group flex flex-col overflow-hidden rounded-2xl border bg-card text-card-foreground transition-shadow hover:shadow-lg focus-visible:ring-3 focus-visible:ring-ring focus-visible:outline-none"
		>
			<div className="flex items-center justify-between gap-2 px-5 pt-4 pb-3">
				<span className="text-sm font-semibold">{course.topicName}</span>
				<SeatBadge seatsLeft={course.seatsLeft} />
			</div>
			<Track />
			<div className="flex flex-1 flex-col gap-2 px-5 pt-4 pb-5">
				<h2 className="font-heading text-2xl leading-tight font-bold text-balance">{course.title}</h2>
				<span className="flex items-center gap-2 text-sm text-muted-foreground">
					<UserRound className="size-4" />
					{course.instructor}
				</span>
			</div>
			<Perforation />
			<div className="flex items-end justify-between gap-3 px-5 pt-3 pb-4">
				<span className="flex items-center gap-2 text-sm">
					<CalendarDays className="size-4 text-muted-foreground" />
					<span>
						{formatDate(course.startsOn)}
						<span className="text-muted-foreground">
							{" "}
							· {weeksBetween(course.startsOn, course.endsOn)} weeks
						</span>
					</span>
				</span>
				<span className="font-heading text-lg leading-none font-bold">{formatPrice(course.price)}</span>
			</div>
		</Link>
	)
}

/** The line runs through the whole ticket; pointing at the ticket brings a train into the station. */
function Track() {
	return (
		<div className="relative h-2.5 bg-(--line)" aria-hidden>
			<span className="absolute top-1/2 left-5 size-6 -translate-y-1/2 rounded-full border-4 border-foreground bg-card" />
			<span className="absolute top-1/2 -left-20 flex h-6 w-16 -translate-y-1/2 items-center justify-center gap-1.5 rounded-full border-3 border-foreground bg-card transition-[left] duration-700 ease-out group-hover:left-3 group-focus-visible:left-3 motion-reduce:transition-none">
				{[0, 1, 2, 3].map((window) => (
					<span key={window} className="h-2 w-2 bg-foreground" />
				))}
			</span>
		</div>
	)
}

/** Where the stub would be torn off: a dashed line between two notches. */
function Perforation() {
	return (
		<div className="relative border-t-2 border-dashed" aria-hidden>
			<span className="absolute -top-2.25 -left-2 size-4 rounded-full border bg-background" />
			<span className="absolute -top-2.25 -right-2 size-4 rounded-full border bg-background" />
		</div>
	)
}
