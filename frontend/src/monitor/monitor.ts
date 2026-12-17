import type { MonitoredEvent } from "./types"

/** The page keeps as many events as the server's buffer. */
export const MAX_EVENTS = 200

/** After the stream ends (server restart, network), the page reconnects after this. */
export const RECONNECT_MS = 3_000

/** The consumer lag table is asked again this often. */
export const LAG_POLL_MS = 5_000

/** Newest first, at most MAX_EVENTS. */
export function addEvent(events: MonitoredEvent[], event: MonitoredEvent): MonitoredEvent[] {
	return [event, ...events].slice(0, MAX_EVENTS)
}

/** "eduflow.enrollment.events" as "enrollment", its DLT as "enrollment DLT". */
export function topicLabel(topic: string): string {
	const dlt = topic.endsWith(".DLT")
	const name = topic
		.replace(/\.DLT$/, "")
		.replace(/^eduflow\./, "")
		.replace(/\.events$/, "")
	return dlt ? `${name} DLT` : name
}

/** A record's place in the log: unique, so usable as a React key. */
export function recordId(record: { topic: string; partition: number; offset: number }): string {
	return `${record.topic}/${record.partition}/${record.offset}`
}

/** JSON indented for reading; anything else (a poison message) as it is. */
export function prettyValue(value: string | null): string {
	if (value === null) {
		return "(no value)"
	}
	try {
		return JSON.stringify(JSON.parse(value), null, 2)
	} catch {
		return value
	}
}

/** The failure rate (0.2) as the whole percent shown in the input ("20"). */
export function percentFromRate(rate: number): string {
	return String(Math.round(rate * 100))
}

/** A whole percent from 0 to 100 as the rate the API takes; null when the text is not one. */
export function rateFromPercent(text: string): number | null {
	const trimmed = text.trim()
	if (!/^\d{1,3}$/.test(trimmed) || Number(trimmed) > 100) {
		return null
	}
	return Number(trimmed) / 100
}
