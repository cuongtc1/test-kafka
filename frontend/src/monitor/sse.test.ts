import { describe, expect, it } from "vitest"
import { createSseParser, type SseMessage } from "./sse"

function parse(...chunks: string[]): SseMessage[] {
	const messages: SseMessage[] = []
	const push = createSseParser((message) => messages.push(message))
	chunks.forEach(push)
	return messages
}

describe("createSseParser", () => {
	it("reads named events as Spring's SseEmitter writes them", () => {
		expect(parse('event:event\ndata:{"offset":1}\n\nevent:event\ndata:{"offset":2}\n\n')).toEqual([
			{ event: "event", data: '{"offset":1}' },
			{ event: "event", data: '{"offset":2}' },
		])
	})

	it("waits for the rest of a message split between chunks", () => {
		expect(parse("event:ev", 'ent\ndata:{"a"', ":1}\n", "\n")).toEqual([{ event: "event", data: '{"a":1}' }])
	})

	it("skips comments, joins data lines and accepts a space after the colon", () => {
		expect(parse(":heartbeat\n\ndata: line one\r\ndata: line two\r\n\r\n")).toEqual([
			{ event: "message", data: "line one\nline two" },
		])
	})

	it("sends nothing until the blank line that ends a message", () => {
		expect(parse("event:event\ndata:{}\n")).toEqual([])
	})
})
