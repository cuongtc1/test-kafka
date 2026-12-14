import type { AdminCourse, CourseRequest } from "@/courses/types"
import { message } from "@/i18n/messages"
import type { FieldMessages } from "@/lib/api"

/** What the inputs hold: always text, as typed. Converted to a CourseRequest only once it is valid. */
export type CourseForm = {
	topicId: string
	title: string
	description: string
	instructor: string
	price: string
	totalSeats: string
	startsOn: string
	endsOn: string
}

/** Limits of CourseRequest on the backend (also the inputs' maxLength). */
export const LIMITS = { title: 120, description: 2000, instructor: 100, priceDigits: 12 } as const

export const EMPTY_FORM: CourseForm = {
	topicId: "",
	title: "",
	description: "",
	instructor: "",
	price: "",
	totalSeats: "",
	startsOn: "",
	endsOn: "",
}

export function formFromCourse(course: AdminCourse): CourseForm {
	return {
		topicId: course.topicId,
		title: course.title,
		description: course.description,
		instructor: course.instructor,
		price: String(course.price),
		totalSeats: String(course.totalSeats),
		startsOn: course.startsOn,
		endsOn: course.endsOn,
	}
}

/**
 * Mirrors the backend checks for instant feedback; the backend checks again (and alone knows the reserved seats:
 * lowering the total below them answers 422, shown as a toast).
 */
export function validateCourseForm(form: CourseForm): FieldMessages {
	const errors: FieldMessages = {}
	for (const field of Object.keys(EMPTY_FORM) as (keyof CourseForm)[]) {
		if (form[field].trim() === "") {
			errors[field] = message("common.validation.required")
		}
	}
	if (errors.price === undefined) {
		const price = form.price.trim()
		if (price.startsWith("-")) {
			errors.price = message("course-admin.validation.negativePrice")
		} else if (!new RegExp(`^\\d{1,${LIMITS.priceDigits}}$`).test(price)) {
			errors.price = message("course-admin.validation.wholeAmount", LIMITS.priceDigits)
		}
	}
	const seats = form.totalSeats.trim()
	if (errors.totalSeats === undefined && !(/^\d+$/.test(seats) && Number(seats) >= 1)) {
		errors.totalSeats = message("course-admin.validation.tooFewSeats", 1)
	}
	// ISO dates (yyyy-mm-dd) compare correctly as text
	if (errors.startsOn === undefined && errors.endsOn === undefined && form.endsOn < form.startsOn) {
		errors.endsOn = message("course-admin.error.endsBeforeStarts")
	}
	return errors
}

/** Only call with a form that passed validateCourseForm. */
export function toRequest(form: CourseForm): CourseRequest {
	return {
		topicId: form.topicId,
		title: form.title.trim(),
		description: form.description.trim(),
		instructor: form.instructor.trim(),
		price: Number(form.price.trim()),
		totalSeats: Number(form.totalSeats.trim()),
		startsOn: form.startsOn,
		endsOn: form.endsOn,
	}
}
