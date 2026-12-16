import { CalendarDays, UserRound } from "lucide-react"
import { Link } from "react-router"
import { LoadError } from "@/components/LoadError"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { hasPending, summariesPath } from "@/enrollments/enrollments"
import type { CourseSummary, MyEnrollment } from "@/enrollments/types"
import { usePollWhile } from "@/enrollments/usePollWhile"
import { message } from "@/i18n/messages"
import { formatDateRange, formatInstantDate } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"

/**
 * SCR05: the student's enrollments, newest first. While one is PENDING the list is asked again every 2 seconds, so the
 * saga's outcome (and the reason of a cancellation) appears without a reload. Course names come from course-service
 * in one extra call: enrollment-service only knows course ids.
 */
export function MyCoursesPage() {
	const enrollments = useApiGet<MyEnrollment[]>("/api/enrollments/mine")
	const pending = hasPending(enrollments.data)
	usePollWhile(pending, enrollments)
	const courses = useApiGet<CourseSummary[]>(summariesPath(enrollments.data))
	const byId = new Map(courses.data?.map((course) => [course.id, course]))

	return (
		<div className="flex flex-col gap-6">
			<div>
				<h1 className="font-heading text-2xl font-semibold">My courses</h1>
				{pending && <p className="text-muted-foreground">{message("my-enrollments.info.processing")}</p>}
			</div>
			{enrollments.data === undefined ? (
				enrollments.error ? (
					<LoadError error={enrollments.error} onRetry={enrollments.reload} />
				) : (
					<Skeleton className="h-28 rounded-xl" />
				)
			) : enrollments.data.length === 0 ? (
				<NoEnrollments />
			) : (
				<ul className="flex flex-col gap-3">
					{enrollments.data.map((enrollment) => (
						<EnrollmentRow
							key={enrollment.id}
							enrollment={enrollment}
							course={byId.get(enrollment.courseId)}
							coursesLoading={courses.loading}
						/>
					))}
				</ul>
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

function EnrollmentRow({
	enrollment,
	course,
	coursesLoading,
}: {
	enrollment: MyEnrollment
	course: CourseSummary | undefined
	coursesLoading: boolean
}) {
	return (
		<li className="flex flex-col gap-3 rounded-xl border bg-card p-5 text-card-foreground sm:flex-row sm:items-start">
			<div className="flex min-w-0 flex-1 flex-col gap-1">
				{course ? (
					<Link to={`/courses/${course.id}`} className="font-heading text-lg font-semibold hover:underline">
						{course.title}
					</Link>
				) : coursesLoading ? (
					<Skeleton className="h-6 w-56" />
				) : (
					<span className="font-heading text-lg font-semibold text-muted-foreground">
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
				{enrollment.status === "CANCELLED" && enrollment.reason && (
					<p className="text-sm text-destructive">{enrollment.reason}</p>
				)}
			</div>
			<div className="flex flex-col items-start gap-1 sm:items-end">
				<EnrollmentStatusBadge status={enrollment.status} />
				<span className="text-xs text-muted-foreground">
					Requested {formatInstantDate(enrollment.createdAt)}
				</span>
			</div>
		</li>
	)
}
