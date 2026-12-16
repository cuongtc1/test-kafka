import { useEffect } from "react"
import type { ApiGetState } from "@/lib/useApiGet"
import { POLL_INTERVAL_MS } from "./enrollments"

/**
 * Reloads `state` every `intervalMs` while `active`. The next request is only planned once the previous answer is in,
 * so a slow server never gets overlapping requests; a failed poll is simply tried again at the next tick.
 */
export function usePollWhile(
	active: boolean,
	{ loading, reload }: Pick<ApiGetState<unknown>, "loading" | "reload">,
	intervalMs = POLL_INTERVAL_MS,
) {
	useEffect(() => {
		if (!active || loading) {
			return
		}
		const timer = setTimeout(reload, intervalMs)
		return () => clearTimeout(timer)
	}, [active, loading, reload, intervalMs])
}
