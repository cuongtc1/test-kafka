import { describe, expect, it } from "vitest"
import type { Page } from "@/courses/types"
import { type AppNotification, badgeLabel, hasMore, nextSize, notificationsPath } from "./notifications"

function page(shown: number, total: number): Page<AppNotification> {
	const item: AppNotification = {
		id: "n",
		type: "WELCOME",
		title: "Welcome to EduFlow",
		body: "Your account is ready.",
		courseId: null,
		read: false,
		createdAt: "2026-12-17T08:00:00Z",
	}
	return {
		content: Array.from({ length: shown }, () => item),
		page: { size: shown, number: 0, totalElements: total, totalPages: 1 },
	}
}

describe("notifications", () => {
	it("asks for the first notifications with a size", () => {
		expect(notificationsPath(20)).toBe("/api/notifications?size=20")
	})

	it("offers more only while some are hidden and the limit is not reached", () => {
		expect(hasMore(undefined, 20)).toBe(false)
		expect(hasMore(page(20, 35), 20)).toBe(true)
		expect(hasMore(page(35, 35), 40)).toBe(false)
		expect(hasMore(page(100, 250), 100)).toBe(false)
	})

	it("grows the page by 20 up to the backend limit", () => {
		expect(nextSize(20)).toBe(40)
		expect(nextSize(90)).toBe(100)
	})

	it("shows the unread count on the bell, capped at 9+", () => {
		expect(badgeLabel(undefined)).toBeNull()
		expect(badgeLabel(0)).toBeNull()
		expect(badgeLabel(3)).toBe("3")
		expect(badgeLabel(12)).toBe("9+")
	})
})
