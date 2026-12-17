import { describe, expect, it } from "vitest"
import { addEvent, MAX_EVENTS, percentFromRate, prettyValue, rateFromPercent, recordId, topicLabel } from "./monitor"
import type { MonitoredEvent } from "./types"

function event(offset: number): MonitoredEvent {
	return {
		topic: "eduflow.enrollment.events",
		partition: 1,
		offset,
		key: "k",
		type: "EnrollmentRequested",
		eventId: `e${offset}`,
		timestamp: "2026-12-17T08:00:00Z",
		deadLetter: false,
		value: "{}",
	}
}

describe("monitor", () => {
	it("puts the newest event first and keeps at most the server's buffer", () => {
		let events: MonitoredEvent[] = []
		for (let offset = 0; offset < MAX_EVENTS + 5; offset++) {
			events = addEvent(events, event(offset))
		}
		expect(events).toHaveLength(MAX_EVENTS)
		expect(events[0].offset).toBe(MAX_EVENTS + 4)
	})

	it("names topics by their service, DLTs included", () => {
		expect(topicLabel("eduflow.enrollment.events")).toBe("enrollment")
		expect(topicLabel("eduflow.payment.events.DLT")).toBe("payment DLT")
		expect(recordId(event(7))).toBe("eduflow.enrollment.events/1/7")
	})

	it("indents JSON and shows anything else as it is", () => {
		expect(prettyValue('{"a":1}')).toBe('{\n  "a": 1\n}')
		expect(prettyValue("not json")).toBe("not json")
		expect(prettyValue(null)).toBe("(no value)")
	})

	it("converts the failure rate to a whole percent and back", () => {
		expect(percentFromRate(0.2)).toBe("20")
		expect(percentFromRate(0.07)).toBe("7")
		expect(rateFromPercent(" 35 ")).toBe(0.35)
		expect(rateFromPercent("100")).toBe(1)
		expect(rateFromPercent("101")).toBeNull()
		expect(rateFromPercent("2.5")).toBeNull()
		expect(rateFromPercent("")).toBeNull()
	})
})
