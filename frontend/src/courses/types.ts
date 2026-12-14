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

/** Spring Data's PagedModel (serialization-mode: via-dto). `number` starts at 0. */
export type Page<T> = {
	content: T[]
	page: { size: number; number: number; totalElements: number; totalPages: number }
}
