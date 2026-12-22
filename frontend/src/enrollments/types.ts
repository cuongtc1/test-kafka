/** Shapes of the enrollment-service answers (step 5.6). */

export type EnrollmentStatus = "PENDING" | "CONFIRMED" | "CANCELLED"

export type SagaEventType =
	| "ENROLLMENT_REQUESTED"
	| "SEAT_RESERVED"
	| "SEAT_REJECTED"
	| "PAYMENT_COMPLETED"
	| "PAYMENT_FAILED"
	| "ENROLLMENT_CONFIRMED"
	| "ENROLLMENT_CANCELLED"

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
	/** The saga events so far, oldest first (see journey.ts). */
	steps: { type: SagaEventType; occurredAt: string }[]
}

/** GET /api/courses/summaries?ids=... (course-service). */
export type CourseSummary = {
	id: string
	topicName: string
	title: string
	instructor: string
	startsOn: string
	endsOn: string
}
