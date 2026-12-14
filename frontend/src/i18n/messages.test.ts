import { describe, expect, it } from "vitest"
import { MESSAGE_AREAS, format, message, messages } from "./messages"

const TYPES = ["error", "success", "info", "warning", "validation", "confirm"]
const KEY = /^([a-z]+(?:-[a-z]+)*)\.([a-z]+)\.([a-z][a-zA-Z0-9]*)$/

type ParsedKey = { key: string; area: string; type: string; name: string }

function parse(key: string): ParsedKey | undefined {
	const match = KEY.exec(key)
	return match ? { key, area: match[1], type: match[2], name: match[3] } : undefined
}

/** Mirrors the backend's MessageKeysConsistencyTest for the frontend catalog (docs/rules/messages.md). */
describe("messages.ts", () => {
	const keys = Object.keys(messages)
	const parsed = keys.map(parse).filter((key): key is ParsedKey => key !== undefined)

	it("uses the <area>.<type>.<name> format with a known area and type", () => {
		expect(keys.filter((key) => parse(key) === undefined)).toEqual([])
		expect(parsed.filter(({ area }) => !(MESSAGE_AREAS as readonly string[]).includes(area))).toEqual([])
		expect(parsed.filter(({ type }) => !TYPES.includes(type))).toEqual([])
	})

	it("groups the areas in order, each in one block", () => {
		const blocks = parsed.map(({ area }) => area).filter((area, i, all) => i === 0 || all[i - 1] !== area)
		const inOrder = [...blocks].sort(
			(a, b) => MESSAGE_AREAS.indexOf(a as never) - MESSAGE_AREAS.indexOf(b as never),
		)
		expect(new Set(blocks).size).toBe(blocks.length) // an area split in two blocks appears twice
		expect(blocks).toEqual(inOrder)
	})

	it("sorts the keys of an area by type, then by name", () => {
		for (const area of MESSAGE_AREAS) {
			const inArea = parsed.filter((key) => key.area === area)
			const sorted = [...inArea].sort((a, b) => a.type.localeCompare(b.type) || a.name.localeCompare(b.name))
			expect(inArea.map(({ key }) => key)).toEqual(sorted.map(({ key }) => key))
		}
	})

	it("has texts without single quotes and only numbered placeholders", () => {
		for (const [key, text] of Object.entries(messages)) {
			expect(text, key).not.toBe("")
			expect(text, key).not.toContain("'")
			expect(text.replace(/\{\d+\}/g, ""), key).not.toMatch(/[{}]/)
		}
	})
})

describe("message()", () => {
	it("returns the text of a key", () => {
		expect(message("common.error.network")).toBe(messages["common.error.network"])
	})

	it("replaces numbered placeholders and keeps those without an argument", () => {
		expect(format("{0} of {1} seats left, {2}", [3, 30])).toBe("3 of 30 seats left, {2}")
		expect(format("{1} before {0}", ["a", "b"])).toBe("b before a")
	})
})
