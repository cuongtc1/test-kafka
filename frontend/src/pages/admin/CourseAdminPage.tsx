import { Pencil, Plus } from "lucide-react"
import { useState } from "react"
import { useSearchParams } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { LoadError } from "@/components/LoadError"
import { DataTable } from "@/components/DataTable"
import { PageHeader } from "@/components/PageHeader"
import { Pager } from "@/components/Pager"
import { SearchBox } from "@/components/SearchBox"
import { SelectBox } from "@/components/SelectBox"
import {
	AlertDialog,
	AlertDialogAction,
	AlertDialogCancel,
	AlertDialogContent,
	AlertDialogDescription,
	AlertDialogFooter,
	AlertDialogHeader,
	AlertDialogTitle,
} from "@/components/ui/alert-dialog"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { LineName } from "@/courses/LineName"
import { SeatBar } from "@/courses/SeatBar"
import { StatusBadge } from "@/courses/StatusBadge"
import type { AdminCourse, CourseStatus, Page, Topic } from "@/courses/types"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { formatDate, formatPrice } from "@/lib/format"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"
import { CourseFormDialog } from "./CourseFormDialog"
import { adminCoursesApiPath, readAdminCourseQuery, toSearchParams, type AdminCourseQuery } from "./query"

const STATUS_CHOICES: { value: CourseStatus | null; label: string }[] = [
	{ value: null, label: "All statuses" },
	{ value: "DRAFT", label: "Draft" },
	{ value: "PUBLISHED", label: "Published" },
	{ value: "UNPUBLISHED", label: "Unpublished" },
]

/** Which form is open. `key` changes on every opening, so the dialog starts from fresh state. */
type FormState = { open: boolean; course: AdminCourse | null; key: number }

/** SCR08: every course whatever its status; create, edit, publish and unpublish. */
export function CourseAdminPage() {
	const { api } = useAuth()
	const [params, setParams] = useSearchParams()
	const query = readAdminCourseQuery(params)
	const courses = useApiGet<Page<AdminCourse>>(adminCoursesApiPath(query))
	const topics = useApiGet<Topic[]>("/api/topics")
	const [form, setForm] = useState<FormState>({ open: false, course: null, key: 0 })
	const [toUnpublish, setToUnpublish] = useState<AdminCourse | null>(null)
	const [busyId, setBusyId] = useState<string | null>(null)

	/** Any filter change goes back to page 1. Typing replaces the history entry; other changes add one. */
	function change(next: Partial<AdminCourseQuery>, replace = false) {
		setParams(toSearchParams({ ...query, page: 1, ...next }), { replace })
	}

	function openForm(course: AdminCourse | null) {
		setForm((previous) => ({ open: true, course, key: previous.key + 1 }))
	}

	function afterCreate() {
		// The new draft is the newest course: show it on page 1 without filters
		if (toSearchParams(query).size === 0) {
			courses.reload()
		} else {
			setParams(new URLSearchParams())
		}
	}

	async function changeStatus(course: AdminCourse, action: "publish" | "unpublish") {
		setBusyId(course.id)
		try {
			const saved = await api.post<AdminCourse>(`/api/admin/courses/${course.id}/${action}`)
			toast.success(
				message(
					action === "publish" ? "course-admin.success.published" : "course-admin.success.unpublished",
					saved.title,
				),
			)
			courses.reload()
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			toast.error(error.message) // e.g. someone else changed it in the meantime
			courses.reload()
		} finally {
			setBusyId(null)
		}
	}

	return (
		<div className="flex flex-col gap-6">
			<PageHeader
				title="Course management"
				actions={
					<Button size="lg" onClick={() => openForm(null)} disabled={!topics.data}>
						<Plus data-icon="inline-start" />
						New course
					</Button>
				}
			>
				{courses.data ? `${courses.data.page.totalElements} courses` : !courses.error && "Loading courses..."}
			</PageHeader>

			<div className="flex flex-col gap-3 sm:flex-row">
				<SearchBox
					value={query.q}
					onSearch={(q) => change({ q }, true)}
					placeholder="Search by title or instructor"
					className="sm:flex-1"
				/>
				<SelectBox
					aria-label="Filter by topic"
					className="w-full sm:w-52"
					value={query.topicId}
					choices={[
						{ value: null, label: "All topics" },
						...(topics.data ?? []).map((topic) => ({
							value: topic.id,
							label: <LineName topicName={topic.name} className="font-normal" />,
						})),
					]}
					onChange={(topicId) => change({ topicId })}
				/>
				<SelectBox
					aria-label="Filter by status"
					className="w-full sm:w-44"
					value={query.status}
					choices={STATUS_CHOICES}
					onChange={(status) => change({ status })}
				/>
			</div>

			<CourseTable
				courses={courses}
				busyId={busyId}
				onEdit={openForm}
				onPublish={(course) => changeStatus(course, "publish")}
				onUnpublish={setToUnpublish}
				onPage={(page) => change({ page })}
			/>

			<CourseFormDialog
				key={form.key}
				open={form.open}
				course={form.course}
				topics={topics.data ?? []}
				onOpenChange={(open) => setForm((previous) => ({ ...previous, open }))}
				onSaved={() => (form.course ? courses.reload() : afterCreate())}
			/>

			<AlertDialog open={toUnpublish !== null} onOpenChange={(open) => !open && setToUnpublish(null)}>
				<AlertDialogContent>
					<AlertDialogHeader>
						<AlertDialogTitle>Unpublish this course?</AlertDialogTitle>
						<AlertDialogDescription>
							{toUnpublish && message("course-admin.confirm.unpublish", toUnpublish.title)}
						</AlertDialogDescription>
					</AlertDialogHeader>
					<AlertDialogFooter>
						<AlertDialogCancel>Keep it published</AlertDialogCancel>
						<AlertDialogAction
							variant="destructive"
							onClick={() => toUnpublish && changeStatus(toUnpublish, "unpublish")}
						>
							Unpublish
						</AlertDialogAction>
					</AlertDialogFooter>
				</AlertDialogContent>
			</AlertDialog>
		</div>
	)
}

type TableProps = {
	courses: ApiGetState<Page<AdminCourse>>
	busyId: string | null
	onEdit: (course: AdminCourse) => void
	onPublish: (course: AdminCourse) => void
	onUnpublish: (course: AdminCourse) => void
	onPage: (page: number) => void
}

function CourseTable({ courses, busyId, onEdit, onPublish, onUnpublish, onPage }: TableProps) {
	const { data, error, loading, reload } = courses
	if (error) {
		return <LoadError error={error} onRetry={reload} />
	}
	if (data === undefined) {
		return <Skeleton className="h-96 rounded-xl" />
	}
	if (data.content.length === 0) {
		return (
			<p className="rounded-xl border bg-card p-8 text-center text-muted-foreground">
				{message("course-admin.info.noResults")}
			</p>
		)
	}
	return (
		<div className={cn("flex flex-col gap-6 transition-opacity", loading && "opacity-60")} aria-busy={loading}>
			<DataTable>
				<TableHeader>
					<TableRow>
						<TableHead>Course</TableHead>
						<TableHead>Topic</TableHead>
						<TableHead>Status</TableHead>
						<TableHead>Starts</TableHead>
						<TableHead className="text-right">Price</TableHead>
						<TableHead className="text-right">Seats</TableHead>
						<TableHead className="text-right">Actions</TableHead>
					</TableRow>
				</TableHeader>
				<TableBody>
					{data.content.map((course) => (
						<TableRow key={course.id}>
							<TableCell className="max-w-72">
								<div className="min-w-0">
									<div className="truncate font-semibold" title={course.title}>
										{course.title}
									</div>
									<div className="truncate text-muted-foreground">{course.instructor}</div>
								</div>
							</TableCell>
							<TableCell>
								<LineName topicName={course.topicName} className="font-normal" />
							</TableCell>
							<TableCell>
								<StatusBadge status={course.status} />
							</TableCell>
							<TableCell data-label="Starts">{formatDate(course.startsOn)}</TableCell>
							<TableCell data-label="Price" className="text-right tabular-nums">
								{formatPrice(course.price)}
							</TableCell>
							<TableCell data-label="Seats" className="text-right tabular-nums" title="Reserved / total">
								<div className="inline-flex flex-col gap-1.5">
									<span>
										{course.reservedSeats} / {course.totalSeats}
									</span>
									<SeatBar
										taken={course.reservedSeats}
										total={course.totalSeats}
										className="h-1.5 w-20"
									/>
								</div>
							</TableCell>
							<TableCell>
								<div className="flex justify-end gap-2">
									<Button
										size="sm"
										variant="ghost"
										onClick={() => onEdit(course)}
										aria-label={`Edit ${course.title}`}
									>
										<Pencil data-icon="inline-start" />
										Edit
									</Button>
									{course.status === "PUBLISHED" ? (
										<Button
											size="sm"
											variant="outline"
											className="w-24"
											disabled={busyId === course.id}
											onClick={() => onUnpublish(course)}
										>
											Unpublish
										</Button>
									) : (
										<Button
											size="sm"
											className="w-24"
											disabled={busyId === course.id}
											onClick={() => onPublish(course)}
										>
											Publish
										</Button>
									)}
								</div>
							</TableCell>
						</TableRow>
					))}
				</TableBody>
			</DataTable>
			<Pager number={data.page.number} totalPages={data.page.totalPages} onPage={onPage} />
		</div>
	)
}
