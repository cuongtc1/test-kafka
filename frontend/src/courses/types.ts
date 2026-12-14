/** Shapes of the course-service answers (step 3.3). Dates are LocalDate strings ("2027-01-11"); prices whole VND. */

export type Topic = { id: string; name: string }

/** GET /api/courses: one card of the catalog. */
export type CatalogCourse = {
	id: string
	topicId: string
	topicName: string
	title: string
	instructor: string
	price: number
	totalSeats: number
	seatsLeft: number
	startsOn: string
	endsOn: string
}

/** GET /api/courses/{id}. */
export type CourseDetail = CatalogCourse & { description: string }

export type CourseStatus = "DRAFT" | "PUBLISHED" | "UNPUBLISHED"

/** GET /api/admin/courses (and every admin answer): every field, whatever the status. */
export type AdminCourse = CourseDetail & {
	reservedSeats: number
	status: CourseStatus
	createdAt: string
	updatedAt: string
}

/** Body of POST /api/admin/courses and PUT /api/admin/courses/{id}. */
export type CourseRequest = {
	topicId: string
	title: string
	description: string
	instructor: string
	price: number
	totalSeats: number
	startsOn: string
	endsOn: string
}

/** Spring Data's PagedModel (serialization-mode: via-dto). `number` starts at 0. */
export type Page<T> = {
	content: T[]
	page: { size: number; number: number; totalElements: number; totalPages: number }
}
