import { CalendarDays, UserRound } from "lucide-react"
import { Link } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { LineName } from "@/courses/LineName"
import { lineColor, lineOf } from "@/courses/lines"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { JourneyLine } from "@/enrollments/JourneyLine"
import { hasPending, summariesPath } from "@/enrollments/enrollments"
import type { CourseSummary, MyEnrollment } from "@/enrollments/types"
import { usePollWhile } from "@/enrollments/usePollWhile"
import { message } from "@/i18n/messages"
import { formatDateRange, formatInstantDate } from "@/lib/format"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"

/**
 * SCR05: the student's enrollments, newest first, the cancelled ones apart. While one is PENDING the list is asked again every second, so the
 * saga's outcome (and the reason of a cancellation) appears without a reload. Course names come from course-service
 * in one extra call: enrollment-service only knows course ids.
 */
export function MyCoursesPage() {
	const enrollments = useApiGet<MyEnrollment[]>("/api/enrollments/mine")
	const pending = hasPending(enrollments.data)
	usePollWhile(pending, enrollments)
	const courses = useApiGet<CourseSummary[]>(summariesPath(enrollments.data))
	const active = enrollments.data?.filter(({ status }) => status !== "CANCELLED") ?? []
	const cancelled = enrollments.data?.filter(({ status }) => status === "CANCELLED") ?? []

	return (
		<div className="flex flex-col gap-6">
			<div>
				<h1 className="font-heading text-4xl font-bold tracking-tight">My courses</h1>
				{pending && <p className="text-muted-foreground">{message("my-enrollments.info.processing")}</p>}
			</div>
			{enrollments.data === undefined ? (
				enrollments.error ? (
					<LoadError error={enrollments.error} onRetry={enrollments.reload} />
				) : (
					<Skeleton className="h-56 rounded-2xl" />
				)
			) : enrollments.data.length === 0 ? (
				<NoEnrollments />
			) : (
				<>
					{active.length > 0 && <Tickets enrollments={active} courses={courses} />}
					{cancelled.length > 0 && (
						<section className="flex flex-col gap-4">
							<h2 className="font-heading text-xl font-bold">Cancelled</h2>
							<Tickets enrollments={cancelled} courses={courses} />
						</section>
					)}
				</>
			)}
		</div>
	)
}

function NoEnrollments() {
	return (
		<div className="flex flex-col items-start gap-3 rounded-xl border bg-card p-6 text-card-foreground">
			<p className="text-muted-foreground">{message("my-enrollments.info.noEnrollments")}</p>
			<Button asChild>
				<Link to="/courses">Browse the catalog</Link>
			</Button>
		</div>
	)
}

function Tickets({ enrollments, courses }: { enrollments: MyEnrollment[]; courses: ApiGetState<CourseSummary[]> }) {
	return (
		<ul className="grid gap-4 xl:grid-cols-2">
			{enrollments.map((enrollment) => (
				<EnrollmentTicket
					key={enrollment.id}
					enrollment={enrollment}
					course={courses.data?.find((course) => course.id === enrollment.courseId)}
					coursesLoading={courses.loading}
				/>
			))}
		</ul>
	)
}

/** One enrollment as a ticket: the edge in the color of the course's line, and how far the saga got. */
function EnrollmentTicket({
	enrollment,
	course,
	coursesLoading,
}: {
	enrollment: MyEnrollment
	course: CourseSummary | undefined
	coursesLoading: boolean
}) {
	return (
		<li
			style={lineColor(lineOf(course?.topicName ?? ""))}
			className="flex overflow-hidden rounded-2xl border bg-card text-card-foreground"
		>
			<span className="w-2.5 shrink-0 bg-(--line)" aria-hidden />
			<div className="flex min-w-0 flex-1 flex-col gap-4 p-5">
				<div className="flex flex-wrap items-center justify-between gap-2">
					{course ? <LineName topicName={course.topicName} /> : <span />}
					<EnrollmentStatusBadge status={enrollment.status} />
				</div>
				<div className="flex flex-col gap-1.5">
					{course ? (
						<Link
							to={`/courses/${course.id}`}
							className="self-start font-heading text-2xl leading-tight font-bold hover:underline"
						>
							{course.title}
						</Link>
					) : coursesLoading ? (
						<Skeleton className="h-8 w-56" />
					) : (
						<span className="font-heading text-2xl leading-tight font-bold text-muted-foreground">
							Course not available
						</span>
					)}
					{course && (
						<p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted-foreground [&_svg]:size-4">
							<span className="flex items-center gap-1.5">
								<UserRound />
								{course.instructor}
							</span>
							<span className="flex items-center gap-1.5">
								<CalendarDays />
								{formatDateRange(course.startsOn, course.endsOn)}
							</span>
						</p>
					)}
				</div>
				<div className="mt-auto flex flex-col gap-3 border-t-2 border-dashed pt-4">
					<JourneyLine enrollment={enrollment} />
					<p className="text-sm text-muted-foreground">
						{enrollment.reason && <span className="text-destructive">{enrollment.reason} </span>}
						Requested on {formatInstantDate(enrollment.createdAt)}.
					</p>
				</div>
			</div>
		</li>
	)
}
