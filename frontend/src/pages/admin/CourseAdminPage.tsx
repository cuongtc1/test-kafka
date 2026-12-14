import { Pencil, Plus } from "lucide-react"
import { useState } from "react"
import { useSearchParams } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { LoadError } from "@/components/LoadError"
import { Pager } from "@/components/Pager"
import { SearchBox } from "@/components/SearchBox"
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
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { Skeleton } from "@/components/ui/skeleton"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { StatusBadge } from "@/courses/StatusBadge"
import type { AdminCourse, CourseStatus, Page, Topic } from "@/courses/types"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { formatDate, formatPrice } from "@/lib/format"
import { cn } from "@/lib/utils"
import { useApiGet, type ApiGetState } from "@/lib/useApiGet"
import { CourseFormDialog } from "./CourseFormDialog"
import { adminCoursesApiPath, readAdminCourseQuery, toSearchParams, type AdminCourseQuery } from "./query"

/** Radix Select items cannot have an empty value, so "no filter" is this sentinel. */
const ALL = "all"

const STATUS_CHOICES: { value: CourseStatus; label: string }[] = [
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
			<div className="flex flex-wrap items-end justify-between gap-4">
				<div>
					<h1 className="font-heading text-2xl font-semibold">Course management</h1>
					<p className="text-muted-foreground">
						{courses.data
							? `${courses.data.page.totalElements} courses`
							: !courses.error && "Loading courses..."}
					</p>
				</div>
				<Button onClick={() => openForm(null)} disabled={!topics.data}>
					<Plus data-icon="inline-start" />
					New course
				</Button>
			</div>

			<div className="flex flex-col gap-3 sm:flex-row">
				<SearchBox
					value={query.q}
					onSearch={(q) => change({ q }, true)}
					placeholder="Search by title or instructor"
					className="sm:flex-1"
				/>
				<Select
					value={query.topicId ?? ALL}
					onValueChange={(value) => change({ topicId: value === ALL ? null : value })}
				>
					<SelectTrigger className="bg-card sm:w-48" aria-label="Filter by topic">
						<SelectValue />
					</SelectTrigger>
					<SelectContent>
						<SelectItem value={ALL}>All topics</SelectItem>
						{(topics.data ?? []).map((topic) => (
							<SelectItem key={topic.id} value={topic.id}>
								{topic.name}
							</SelectItem>
						))}
					</SelectContent>
				</Select>
				<Select
					value={query.status ?? ALL}
					onValueChange={(value) =>
						change({ status: STATUS_CHOICES.find((s) => s.value === value)?.value ?? null })
					}
				>
					<SelectTrigger className="bg-card sm:w-40" aria-label="Filter by status">
						<SelectValue />
					</SelectTrigger>
					<SelectContent>
						<SelectItem value={ALL}>All statuses</SelectItem>
						{STATUS_CHOICES.map(({ value, label }) => (
							<SelectItem key={value} value={value}>
								{label}
							</SelectItem>
						))}
					</SelectContent>
				</Select>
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
			<div className="rounded-xl border bg-card">
				<Table>
					<TableHeader>
						<TableRow>
							<TableHead className="pl-4">Course</TableHead>
							<TableHead>Topic</TableHead>
							<TableHead>Status</TableHead>
							<TableHead>Starts</TableHead>
							<TableHead className="text-right">Price</TableHead>
							<TableHead className="text-right">Seats</TableHead>
							<TableHead className="pr-4 text-right">Actions</TableHead>
						</TableRow>
					</TableHeader>
					<TableBody>
						{data.content.map((course) => (
							<TableRow key={course.id}>
								<TableCell className="max-w-72 pl-4">
									<div className="truncate font-medium" title={course.title}>
										{course.title}
									</div>
									<div className="truncate text-muted-foreground">{course.instructor}</div>
								</TableCell>
								<TableCell>{course.topicName}</TableCell>
								<TableCell>
									<StatusBadge status={course.status} />
								</TableCell>
								<TableCell>{formatDate(course.startsOn)}</TableCell>
								<TableCell className="text-right tabular-nums">{formatPrice(course.price)}</TableCell>
								<TableCell className="text-right tabular-nums" title="Reserved / total">
									{course.reservedSeats} / {course.totalSeats}
								</TableCell>
								<TableCell className="pr-4">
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
				</Table>
			</div>
			<Pager number={data.page.number} totalPages={data.page.totalPages} onPage={onPage} />
		</div>
	)
}
