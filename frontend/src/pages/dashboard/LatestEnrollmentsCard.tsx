import { LoadError } from "@/components/LoadError"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { Skeleton } from "@/components/ui/skeleton"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import type { LatestEnrollment } from "@/dashboard/dashboard"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { summariesPath } from "@/enrollments/enrollments"
import type { CourseSummary } from "@/enrollments/types"
import { message } from "@/i18n/messages"
import { formatInstantDateTime } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"

/** The 10 newest enrollments. Student names come with them; course titles from course-service in one more call. */
export function LatestEnrollmentsCard() {
	const latest = useApiGet<LatestEnrollment[]>("/api/admin/dashboard/enrollments/latest")
	const courses = useApiGet<CourseSummary[]>(summariesPath(latest.data))
	const titles = new Map(courses.data?.map((course) => [course.id, course.title]))

	return (
		<Card>
			<CardHeader>
				<CardTitle>Latest enrollments</CardTitle>
			</CardHeader>
			<CardContent>
				{latest.data === undefined ? (
					latest.error ? (
						<LoadError error={latest.error} onRetry={latest.reload} />
					) : (
						<Skeleton className="h-40" />
					)
				) : latest.data.length === 0 ? (
					<p className="text-sm text-muted-foreground">{message("dashboard.info.noEnrollments")}</p>
				) : (
					<Table>
						<TableHeader>
							<TableRow>
								<TableHead>Student</TableHead>
								<TableHead>Course</TableHead>
								<TableHead>Status</TableHead>
								<TableHead>Requested</TableHead>
							</TableRow>
						</TableHeader>
						<TableBody>
							{latest.data.map((enrollment) => (
								<TableRow key={enrollment.id}>
									<TableCell>
										<div className="font-medium">{enrollment.studentName ?? "Unknown student"}</div>
										<div className="text-xs text-muted-foreground">
											{enrollment.studentEmail ?? enrollment.studentId}
										</div>
									</TableCell>
									<TableCell>
										{titles.get(enrollment.courseId) ??
											(courses.loading ? (
												<Skeleton className="h-4 w-40" />
											) : (
												"Course not available"
											))}
									</TableCell>
									<TableCell>
										<div className="flex flex-col items-start gap-1">
											<EnrollmentStatusBadge status={enrollment.status} />
											{enrollment.reason && (
												<span className="max-w-64 text-xs whitespace-normal text-destructive">
													{enrollment.reason}
												</span>
											)}
										</div>
									</TableCell>
									<TableCell className="text-muted-foreground">
										{formatInstantDateTime(enrollment.createdAt)}
									</TableCell>
								</TableRow>
							))}
						</TableBody>
					</Table>
				)}
			</CardContent>
		</Card>
	)
}
