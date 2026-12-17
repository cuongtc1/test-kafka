import { createContext, useContext } from "react"

export type UnreadCount = {
	/** Unread notifications of the student; undefined before the first answer (and for admins). */
	count: number | undefined
	/** Asks again now, e.g. right after the student read one. */
	refresh: () => void
}

export const UnreadCountContext = createContext<UnreadCount>({ count: undefined, refresh: () => {} })

export function useUnreadCount(): UnreadCount {
	return useContext(UnreadCountContext)
}
