/**
 * The catalog filters live in the URL (?q=kafka&topic=...&page=2): a reload, the back button or a shared link shows
 * the same page. Pages are 1-based in the URL for people, 0-based in the API (Spring Data).
 */
export type CatalogQuery = { q: string; topicId: string | null; page: number }

export function readCatalogQuery(params: URLSearchParams): CatalogQuery {
	const page = Number.parseInt(params.get("page") ?? "", 10)
	return {
		q: params.get("q")?.trim() ?? "",
		topicId: params.get("topic") || null,
		page: Number.isInteger(page) && page >= 1 ? page : 1,
	}
}

/** The URL search params of a query, leaving out the defaults so a plain catalog stays at "/courses". */
export function toSearchParams(query: CatalogQuery): URLSearchParams {
	const params = new URLSearchParams()
	if (query.q !== "") {
		params.set("q", query.q)
	}
	if (query.topicId !== null) {
		params.set("topic", query.topicId)
	}
	if (query.page > 1) {
		params.set("page", String(query.page))
	}
	return params
}

/** GET /api/courses with the query's filters (page size: the backend default, 12). */
export function catalogApiPath(query: CatalogQuery): string {
	const params = new URLSearchParams({ page: String(query.page - 1) })
	if (query.q !== "") {
		params.set("q", query.q)
	}
	if (query.topicId !== null) {
		params.set("topicId", query.topicId)
	}
	return `/api/courses?${params}`
}
