import { History } from "lucide-react"
import { useState } from "react"
import { useSearchParams } from "react-router"
import { LoadError } from "@/components/LoadError"
import { DataTable } from "@/components/DataTable"
import { PageHeader } from "@/components/PageHeader"
import { Pager } from "@/components/Pager"
import { SearchBox } from "@/components/SearchBox"
import { SelectBox } from "@/components/SelectBox"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import type { AdminCourse, Page } from "@/courses/types"
import {
	adminEnrollmentsApiPath,
	COURSE_CHOICES_PATH,
	readEnrollmentQuery,
	toSearchParams,
	type AdminEnrollment,
	type EnrollmentQuery,
} from "@/enrollments/admin"
import { summariesPath } from "@/enrollments/enrollments"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import type { CourseSummary, EnrollmentStatus } from "@/enrollments/types"
import { message } from "@/i18n/messages"
import { formatInstantDateTime } from "@/lib/format"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"
import { CancelDialog } from "./CancelDialog"
import { TimelineDialog } from "./TimelineDialog"

const STATUS_CHOICES: { value: EnrollmentStatus | null; label: string }[] = [
	{ value: null, label: "All statuses" },
	{ value: "PENDING", label: "Processing" },
	{ value: "CONFIRMED", label: "Enrolled" },
	{ value: "CANCELLED", label: "Cancelled" },
]

/** SCR09: every enrollment, filtered by student, course and status, the event timeline of each one, and a way out
 * for one that is stuck. */
export function EnrollmentAdminPage() {
	const [params, setParams] = useSearchParams()
	const query = readEnrollmentQuery(params)
	const enrollments = useApiGet<Page<AdminEnrollment>>(adminEnrollmentsApiPath(query))
	const courseChoices = useApiGet<Page<AdminCourse>>(COURSE_CHOICES_PATH)
	// Titles of the courses on this page, published or not (the choices above may not hold every course)
	const summaries = useApiGet<CourseSummary[]>(summariesPath(enrollments.data?.content))
	const titles = new Map<string, string>([
		...(courseChoices.data?.content ?? []).map((course): [string, string] => [course.id, course.title]),
		...(summaries.data ?? []).map((course): [string, string] => [course.id, course.title]),
	])
	const [opened, setOpened] = useState<AdminEnrollment | null>(null)
	const [toCancel, setToCancel] = useState<AdminEnrollment | null>(null)

	/** Any filter change goes back to page 1. Typing replaces the history entry; other changes add one. */
	function change(next: Partial<EnrollmentQuery>, replace = false) {
		setParams(toSearchParams({ ...query, page: 1, ...next }), { replace })
	}

	return (
		<div className="flex flex-col gap-6">
			<PageHeader title="Enrollment management">
				{enrollments.data
					? `${enrollments.data.page.totalElements} enrollments`
					: !enrollments.error && "Loading enrollments..."}
			</PageHeader>

			<div className="flex flex-col gap-3 sm:flex-row">
				<SearchBox
					value={query.student}
					onSearch={(student) => change({ student }, true)}
					placeholder="Search by student name or email"
					className="sm:flex-1"
				/>
				<SelectBox
					aria-label="Filter by course"
					className="w-full sm:w-64"
					value={query.courseId}
					choices={[
						{ value: null, label: "All courses" },
						...(courseChoices.data?.content ?? []).map(({ id, title }) => ({ value: id, label: title })),
					]}
					onChange={(courseId) => change({ courseId })}
				/>
				<SelectBox
					aria-label="Filter by status"
					className="w-full sm:w-44"
					value={query.status}
					choices={STATUS_CHOICES}
					onChange={(status) => change({ status })}
				/>
			</div>

			<EnrollmentTable
				enrollments={enrollments}
				titles={titles}
				titlesLoading={summaries.loading}
				onOpen={setOpened}
				onCancel={setToCancel}
				onPage={(page) => change({ page })}
			/>

			<TimelineDialog
				enrollmentId={opened?.id ?? null}
				courseTitle={opened ? (titles.get(opened.courseId) ?? null) : null}
				onClose={() => setOpened(null)}
			/>

			<CancelDialog
				enrollment={toCancel}
				courseTitle={toCancel ? (titles.get(toCancel.courseId) ?? null) : null}
				onClose={() => setToCancel(null)}
				onDone={enrollments.reload}
			/>
		</div>
	)
}

type TableProps = {
	enrollments: ApiGetState<Page<AdminEnrollment>>
	titles: Map<string, string>
	titlesLoading: boolean
	onOpen: (enrollment: AdminEnrollment) => void
	onCancel: (enrollment: AdminEnrollment) => void
	onPage: (page: number) => void
}

function EnrollmentTable({ enrollments, titles, titlesLoading, onOpen, onCancel, onPage }: TableProps) {
	const { data, error, loading, reload } = enrollments
	if (error) {
		return <LoadError error={error} onRetry={reload} />
	}
	if (data === undefined) {
		return <Skeleton className="h-96 rounded-xl" />
	}
	if (data.content.length === 0) {
		return (
			<p className="rounded-xl border bg-card p-8 text-center text-muted-foreground">
				{message("enrollment-admin.info.noResults")}
			</p>
		)
	}
	return (
		<div className={cn("flex flex-col gap-6 transition-opacity", loading && "opacity-60")} aria-busy={loading}>
			<DataTable>
				<TableHeader>
					<TableRow>
						<TableHead>Student</TableHead>
						<TableHead>Course</TableHead>
						<TableHead>Status</TableHead>
						<TableHead>Requested</TableHead>
						<TableHead className="text-right">Actions</TableHead>
					</TableRow>
				</TableHeader>
				<TableBody>
					{data.content.map((enrollment) => (
						<TableRow key={enrollment.id}>
							<TableCell className="max-w-64">
								<div className="min-w-0">
									<div className="truncate font-medium">
										{enrollment.studentName ?? "Unknown student"}
									</div>
									<div className="truncate text-xs text-muted-foreground">
										{enrollment.studentEmail ?? enrollment.studentId}
									</div>
								</div>
							</TableCell>
							<TableCell className="max-w-72">
								<div className="truncate" title={titles.get(enrollment.courseId)}>
									{titles.get(enrollment.courseId) ??
										(titlesLoading ? <Skeleton className="h-4 w-40" /> : "Course not available")}
								</div>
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
							<TableCell data-label="Requested" className="text-muted-foreground tabular-nums">
								{formatInstantDateTime(enrollment.createdAt)}
							</TableCell>
							<TableCell className="text-right">
								{enrollment.status === "PENDING" && (
									<Button size="sm" variant="outline" onClick={() => onCancel(enrollment)}>
										Cancel
									</Button>
								)}
								<Button size="sm" variant="ghost" onClick={() => onOpen(enrollment)}>
									<History data-icon="inline-start" />
									Timeline
								</Button>
							</TableCell>
						</TableRow>
					))}
				</TableBody>
			</DataTable>
			<Pager number={data.page.number} totalPages={data.page.totalPages} onPage={onPage} />
		</div>
	)
}
