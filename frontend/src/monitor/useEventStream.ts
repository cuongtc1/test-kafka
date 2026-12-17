import { useEffect, useState } from "react"
import { loadSession } from "@/auth/session"
import { addEvent, RECONNECT_MS } from "./monitor"
import { readEventStream, StreamError } from "./sse"
import type { MonitoredEvent } from "./types"

/** "denied": the server refused the token (logged out, not an admin): reconnecting would not help. */
export type StreamStatus = "connecting" | "live" | "reconnecting" | "denied"

/**
 * Follows the live event stream at `path`. On every (re)connection the server first sends its recent records, so the
 * list starts over from them; when the stream ends, the hook reconnects after a few seconds.
 */
export function useEventStream(path: string): { events: MonitoredEvent[]; status: StreamStatus } {
	const [events, setEvents] = useState<MonitoredEvent[]>([])
	const [status, setStatus] = useState<StreamStatus>("connecting")

	useEffect(() => {
		const controller = new AbortController()
		let timer: ReturnType<typeof setTimeout> | undefined

		async function connect() {
			const token = loadSession()?.accessToken
			if (token === undefined) {
				setStatus("denied")
				return
			}
			try {
				await readEventStream(
					path,
					token,
					controller.signal,
					() => {
						setEvents([])
						setStatus("live")
					},
					(message) => {
						if (message.event === "event") {
							const event = JSON.parse(message.data) as MonitoredEvent
							setEvents((current) => addEvent(current, event))
						}
					},
				)
			} catch (error) {
				if (controller.signal.aborted) {
					return
				}
				if (error instanceof StreamError && (error.status === 401 || error.status === 403)) {
					setStatus("denied")
					return
				}
			}
			if (!controller.signal.aborted) {
				setStatus("reconnecting")
				timer = setTimeout(() => void connect(), RECONNECT_MS)
			}
		}

		void connect()
		return () => {
			controller.abort()
			clearTimeout(timer)
		}
	}, [path])

	return { events, status }
}
