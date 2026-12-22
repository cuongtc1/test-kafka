import type { MyEnrollment } from "./types"

/**
 * How often a page asks again while the saga is running. The saga usually ends within about 3 seconds (seat, then a
 * 2-second simulated payment): asking every second lets the student see each station of the journey go by.
 */
export const POLL_INTERVAL_MS = 1000

/** True while one of the enrollments still waits for the saga: the page keeps polling until none does. */
export function hasPending(enrollments: readonly MyEnrollment[] | undefined): boolean {
	return enrollments?.some((enrollment) => enrollment.status === "PENDING") ?? false
}

/**
 * The course names of a list of enrollments, in one call: each course once, in a stable order (so the path, and the
 * request, do not change when only a status does). `null` when there is nothing to ask.
 */
export function summariesPath(enrollments: readonly { courseId: string }[] | undefined): string | null {
	const ids = [...new Set(enrollments?.map((enrollment) => enrollment.courseId))].sort()
	return ids.length === 0 ? null : `/api/courses/summaries?ids=${ids.map(encodeURIComponent).join(",")}`
}
