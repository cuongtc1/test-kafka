import { describe, expect, it } from "vitest"
import { adminCoursesApiPath, readAdminCourseQuery, toSearchParams } from "./query"

describe("admin course query", () => {
	it("reads known statuses only", () => {
		expect(readAdminCourseQuery(new URLSearchParams("status=DRAFT")).status).toBe("DRAFT")
		expect(readAdminCourseQuery(new URLSearchParams("status=ARCHIVED")).status).toBeNull()
		expect(readAdminCourseQuery(new URLSearchParams(""))).toEqual({ q: "", topicId: null, status: null, page: 1 })
	})

	it("round-trips through the URL", () => {
		const query = { q: "java", topicId: "t1", status: "PUBLISHED" as const, page: 2 }
		expect(readAdminCourseQuery(toSearchParams(query))).toEqual(query)
	})

	it("asks the admin API for the 0-based page", () => {
		expect(adminCoursesApiPath({ q: "", topicId: null, status: null, page: 1 })).toBe("/api/admin/courses?page=0")
		expect(adminCoursesApiPath({ q: "java", topicId: null, status: "DRAFT", page: 2 })).toBe(
			"/api/admin/courses?page=1&q=java&status=DRAFT",
		)
	})
})
