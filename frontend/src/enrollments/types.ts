/** Shapes of the enrollment-service answers (step 5.6). */

export type EnrollmentStatus = "PENDING" | "CONFIRMED" | "CANCELLED"

/** GET /api/enrollments/mine: newest first. */
export type MyEnrollment = {
	id: string
	courseId: string
	status: EnrollmentStatus
	/** Message key of the cancellation reason, `null` unless CANCELLED. */
	reasonCode: string | null
	/** Its text, ready to show (backend messages are never rewritten). */
	reason: string | null
	createdAt: string
	/** When the status last changed: the end of the saga once it is not PENDING. */
	updatedAt: string
}

/** GET /api/courses/summaries?ids=... (course-service). */
export type CourseSummary = {
	id: string
	title: string
	instructor: string
	startsOn: string
	endsOn: string
}
