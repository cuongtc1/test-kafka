import { useState, type FormEvent } from "react"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { fieldAria } from "@/components/fieldAria"
import { DateField } from "@/components/DateField"
import { Field, FormField } from "@/components/FormField"
import { SelectBox } from "@/components/SelectBox"
import { Button } from "@/components/ui/button"
import {
	Dialog,
	DialogClose,
	DialogContent,
	DialogDescription,
	DialogFooter,
	DialogHeader,
	DialogTitle,
} from "@/components/ui/dialog"
import { Textarea } from "@/components/ui/textarea"
import { LineName } from "@/courses/LineName"
import type { AdminCourse, Topic } from "@/courses/types"
import { message } from "@/i18n/messages"
import { ApiError, fieldMessages, type FieldMessages } from "@/lib/api"
import { formatPrice } from "@/lib/format"
import { EMPTY_FORM, formFromCourse, LIMITS, toRequest, validateCourseForm, type CourseForm } from "./courseForm"

type Props = {
	open: boolean
	/** The course to edit, or null to create one. Give the dialog a new `key` for each opening to reset the form. */
	course: AdminCourse | null
	topics: Topic[]
	onOpenChange: (open: boolean) => void
	onSaved: (course: AdminCourse) => void
}

/** SCR08's create / edit form. A new course starts as a draft; the backend checks everything again. */
export function CourseFormDialog({ open, course, topics, onOpenChange, onSaved }: Props) {
	const { api } = useAuth()
	const [form, setForm] = useState<CourseForm>(() => (course ? formFromCourse(course) : EMPTY_FORM))
	const [errors, setErrors] = useState<FieldMessages>({})
	const [saving, setSaving] = useState(false)

	/** Editing a field hides its message: it was about the old value. */
	function set(field: keyof CourseForm, value: string) {
		setForm((previous) => ({ ...previous, [field]: value }))
		setErrors((previous) => ({ ...previous, [field]: undefined }))
	}

	/** The props shared by the text inputs: value, change handler, message. */
	function bind(field: keyof CourseForm) {
		return {
			id: field,
			value: form[field],
			onChange: (event: { target: { value: string } }) => set(field, event.target.value),
			error: errors[field],
		}
	}

	function bindDate(field: "startsOn" | "endsOn") {
		return { ...bind(field), onChange: (value: string) => set(field, value) }
	}

	async function submit(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		const invalid = validateCourseForm(form)
		setErrors(invalid)
		if (Object.keys(invalid).length > 0) {
			return
		}
		setSaving(true)
		try {
			const body = toRequest(form)
			const saved = course
				? await api.put<AdminCourse>(`/api/admin/courses/${course.id}`, body)
				: await api.post<AdminCourse>("/api/admin/courses", body)
			toast.success(
				message(course ? "course-admin.success.updated" : "course-admin.success.created", saved.title),
			)
			onSaved(saved)
			onOpenChange(false)
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			setErrors(fieldMessages(error))
			if (error.fieldErrors.length === 0) {
				toast.error(error.message) // e.g. fewer seats than already reserved
			}
		} finally {
			setSaving(false)
		}
	}

	const price = form.price.trim()
	const priceHint = /^\d{1,12}$/.test(price) ? formatPrice(Number(price)) : "Whole amount in VND"
	const seatsHint = course && course.reservedSeats > 0 ? `${course.reservedSeats} already reserved` : undefined

	return (
		<Dialog open={open} onOpenChange={(next) => !saving && onOpenChange(next)}>
			<DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-xl">
				<DialogHeader>
					<DialogTitle className="text-2xl font-bold">{course ? "Edit course" : "New course"}</DialogTitle>
					<DialogDescription>
						{course
							? course.status === "PUBLISHED"
								? "Students see the changes as soon as you save."
								: "Students do not see this course until it is published."
							: "The course is saved as a draft. Publish it when it is ready."}
					</DialogDescription>
				</DialogHeader>
				<form onSubmit={submit} noValidate className="flex flex-col gap-4 [&_input]:h-10 [&_input]:px-3">
					<Field id="topicId" label="Topic" error={errors.topicId}>
						<SelectBox
							id="topicId"
							className="w-full"
							value={form.topicId}
							choices={topics.map(({ id, name }) => ({
								value: id,
								label: <LineName topicName={name} className="font-normal" />,
							}))}
							onChange={(value) => set("topicId", value)}
							placeholder="Choose a topic"
							{...fieldAria("topicId", errors.topicId)}
						/>
					</Field>
					<FormField label="Title" maxLength={LIMITS.title} autoFocus {...bind("title")} />
					<FormField label="Instructor" maxLength={LIMITS.instructor} {...bind("instructor")} />
					<Field id="description" label="Description" error={errors.description}>
						<Textarea
							id="description"
							rows={4}
							maxLength={LIMITS.description}
							value={form.description}
							onChange={(event) => set("description", event.target.value)}
							{...fieldAria("description", errors.description)}
						/>
					</Field>
					<div className="grid gap-4 sm:grid-cols-2">
						<FormField label="Price" inputMode="numeric" hint={priceHint} {...bind("price")} />
						<FormField label="Seats" inputMode="numeric" hint={seatsHint} {...bind("totalSeats")} />
						<DateField label="Starts on" {...bindDate("startsOn")} />
						<DateField label="Ends on" min={form.startsOn || undefined} {...bindDate("endsOn")} />
					</div>
					<DialogFooter>
						<DialogClose asChild>
							<Button type="button" variant="outline" disabled={saving}>
								Cancel
							</Button>
						</DialogClose>
						<Button type="submit" disabled={saving}>
							{saving ? "Saving..." : course ? "Save changes" : "Create draft"}
						</Button>
					</DialogFooter>
				</form>
			</DialogContent>
		</Dialog>
	)
}
