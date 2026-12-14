import type { CourseStatus } from "@/courses/types"

const STATUSES: readonly CourseStatus[] = ["DRAFT", "PUBLISHED", "UNPUBLISHED"]

/** The course table's filters, kept in the URL like the catalog's (?q, topic, status, 1-based page). */
export type AdminCourseQuery = { q: string; topicId: string | null; status: CourseStatus | null; page: number }

export function readAdminCourseQuery(params: URLSearchParams): AdminCourseQuery {
	const page = Number.parseInt(params.get("page") ?? "", 10)
	const status = params.get("status")
	return {
		q: params.get("q")?.trim() ?? "",
		topicId: params.get("topic") || null,
		status: STATUSES.find((known) => known === status) ?? null,
		page: Number.isInteger(page) && page >= 1 ? page : 1,
	}
}

export function toSearchParams(query: AdminCourseQuery): URLSearchParams {
	const params = new URLSearchParams()
	if (query.q !== "") {
		params.set("q", query.q)
	}
	if (query.topicId !== null) {
		params.set("topic", query.topicId)
	}
	if (query.status !== null) {
		params.set("status", query.status)
	}
	if (query.page > 1) {
		params.set("page", String(query.page))
	}
	return params
}

/** GET /api/admin/courses: every status, newest first, 0-based page. */
export function adminCoursesApiPath(query: AdminCourseQuery): string {
	const params = new URLSearchParams({ page: String(query.page - 1) })
	if (query.q !== "") {
		params.set("q", query.q)
	}
	if (query.topicId !== null) {
		params.set("topicId", query.topicId)
	}
	if (query.status !== null) {
		params.set("status", query.status)
	}
	return `/api/admin/courses?${params}`
}
