import { describe, expect, it } from "vitest"
import { catalogApiPath, readCatalogQuery, toSearchParams } from "./query"

describe("catalog query", () => {
	it("reads the URL, with defaults for missing or broken values", () => {
		expect(readCatalogQuery(new URLSearchParams(""))).toEqual({ q: "", topicId: null, page: 1 })
		expect(readCatalogQuery(new URLSearchParams("q=+kafka+&topic=t1&page=3"))).toEqual({
			q: "kafka",
			topicId: "t1",
			page: 3,
		})
		expect(readCatalogQuery(new URLSearchParams("page=0")).page).toBe(1)
		expect(readCatalogQuery(new URLSearchParams("page=abc")).page).toBe(1)
	})

	it("writes only what differs from the defaults", () => {
		expect(toSearchParams({ q: "", topicId: null, page: 1 }).toString()).toBe("")
		expect(toSearchParams({ q: "data & ai", topicId: "t1", page: 2 }).toString()).toBe(
			"q=data+%26+ai&topic=t1&page=2",
		)
	})

	it("asks the API for the 0-based page", () => {
		expect(catalogApiPath({ q: "", topicId: null, page: 1 })).toBe("/api/courses?page=0")
		expect(catalogApiPath({ q: "100%", topicId: "t1", page: 3 })).toBe("/api/courses?page=2&q=100%25&topicId=t1")
	})
})
