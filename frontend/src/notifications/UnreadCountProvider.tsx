import type { ReactNode } from "react"
import { usePollWhile } from "@/enrollments/usePollWhile"
import { useApiGet } from "@/lib/useApiGet"
import { UNREAD_POLL_MS } from "./notifications"
import { UnreadCountContext } from "./unread-count"

/**
 * Keeps the bell's counter: asked every 30 seconds while a student is logged in. One request for the whole layout,
 * shared by the bell and SCR06 through a context, so reading a notification updates the bell at once.
 */
export function UnreadCountProvider({ enabled, children }: { enabled: boolean; children: ReactNode }) {
	const state = useApiGet<{ count: number }>(enabled ? "/api/notifications/unread-count" : null)
	usePollWhile(enabled, state, UNREAD_POLL_MS)
	return (
		<UnreadCountContext.Provider value={{ count: state.data?.count, refresh: state.reload }}>
			{children}
		</UnreadCountContext.Provider>
	)
}
