import { useCallback, useEffect, useState } from "react"
import { useAuth } from "@/auth/auth-context"
import { message } from "@/i18n/messages"
import { ApiError } from "./api"

export type ApiGetState<T> = {
	/** The last answer. Kept while a new path loads, so the page does not flash empty between two searches. */
	data: T | undefined
	/** The failure of the current request, if it failed. */
	error: ApiError | undefined
	loading: boolean
	reload: () => void
}

/** What came back, and for which request ("path#attempt"). */
type Result<T> = { request: string | null; data?: T; error?: ApiError }

/**
 * GETs `path` and follows it: a new path starts a new request, and the answer of an older one is ignored if it comes
 * back later (typing "ka", then "kafka", must never end up showing the results of "ka").
 *
 * "Loading" is not stored but derived: the current request is loading as long as the result belongs to another one.
 *
 * A `null` path means "nothing to ask yet" (e.g. it depends on another answer): no request, not loading.
 */
export function useApiGet<T>(path: string | null): ApiGetState<T> {
	const { api } = useAuth()
	const [attempt, setAttempt] = useState(0)
	const [result, setResult] = useState<Result<T>>({ request: null })
	const request = path === null ? null : `${path}#${attempt}`

	useEffect(() => {
		if (path === null) {
			return
		}
		let current = true
		api.get<T>(path).then(
			(data) => {
				if (current) {
					setResult({ request, data })
				}
			},
			(failure: unknown) => {
				const error =
					failure instanceof ApiError
						? failure
						: new ApiError(0, "common.error.unexpected", message("common.error.unexpected"))
				if (current) {
					setResult((previous) => ({ request, data: previous.data, error }))
				}
			},
		)
		return () => {
			current = false
		}
	}, [api, path, request])

	const reload = useCallback(() => setAttempt((n) => n + 1), [])
	if (request === null) {
		return { data: undefined, error: undefined, loading: false, reload }
	}
	const settled = result.request === request
	return { data: result.data, error: settled ? result.error : undefined, loading: !settled, reload }
}
