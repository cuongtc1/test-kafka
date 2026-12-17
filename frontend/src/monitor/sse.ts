/** One Server-Sent Event: its `event:` name ("message" when it has none) and its `data:` lines joined. */
export type SseMessage = { event: string; data: string }

/**
 * Splits a text/event-stream into messages. Feed it the chunks as they arrive: a chunk may end in the middle of a
 * line, which is kept until the rest comes. A blank line ends a message; lines starting with ":" are comments (the
 * server's heartbeat).
 *
 * The browser's EventSource does this too, but it cannot send an Authorization header: the page reads the stream
 * with fetch instead, and parses it here.
 */
export function createSseParser(onMessage: (message: SseMessage) => void): (chunk: string) => void {
	let pending = ""
	let event = ""
	let data: string[] = []

	return (chunk) => {
		pending += chunk
		const lines = pending.split("\n")
		pending = lines.pop() ?? ""
		for (const raw of lines) {
			const line = raw.endsWith("\r") ? raw.slice(0, -1) : raw
			if (line === "") {
				if (data.length > 0) {
					onMessage({ event: event || "message", data: data.join("\n") })
				}
				event = ""
				data = []
				continue
			}
			if (line.startsWith(":")) {
				continue
			}
			const colon = line.indexOf(":")
			const field = colon === -1 ? line : line.slice(0, colon)
			const value = colon === -1 ? "" : line.slice(colon + 1).replace(/^ /, "")
			if (field === "event") {
				event = value
			} else if (field === "data") {
				data.push(value)
			}
		}
	}
}

/** The stream answered with an error status (401, 403, 5xx...). */
export class StreamError extends Error {
	readonly status: number

	constructor(status: number) {
		super(`Event stream answered ${status}`)
		this.name = "StreamError"
		this.status = status
	}
}

/**
 * Opens `path` as an event stream and calls `onMessage` for each message until the server closes it (resolves) or the
 * request fails (rejects). `onOpen` runs once the server accepted the request.
 */
export async function readEventStream(
	path: string,
	token: string,
	signal: AbortSignal,
	onOpen: () => void,
	onMessage: (message: SseMessage) => void,
): Promise<void> {
	const response = await fetch(path, {
		headers: { Accept: "text/event-stream", Authorization: `Bearer ${token}` },
		signal,
	})
	if (!response.ok || response.body === null) {
		throw new StreamError(response.status)
	}
	onOpen()
	const push = createSseParser(onMessage)
	const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
	for (;;) {
		const { value, done } = await reader.read()
		if (done) {
			return
		}
		push(value)
	}
}
