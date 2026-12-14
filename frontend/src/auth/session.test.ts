import { describe, expect, it } from "vitest"
import { clearSession, loadSession, saveSession, sessionFromLogin, type LoginResponse } from "./session"

class MemoryStorage implements Storage {
	private readonly items = new Map<string, string>()
	get length() {
		return this.items.size
	}
	clear() {
		this.items.clear()
	}
	getItem(key: string) {
		return this.items.get(key) ?? null
	}
	key(index: number) {
		return [...this.items.keys()][index] ?? null
	}
	removeItem(key: string) {
		this.items.delete(key)
	}
	setItem(key: string, value: string) {
		this.items.set(key, value)
	}
}

const LOGIN: LoginResponse = {
	accessToken: "header.payload.signature",
	tokenType: "Bearer",
	expiresIn: 3600,
	user: {
		id: "00000000-0000-7000-8000-000000000011",
		email: "s@eduflow.local",
		fullName: "Student",
		role: "STUDENT",
	},
}

describe("session", () => {
	it("expires expiresIn seconds after the login", () => {
		expect(sessionFromLogin(LOGIN, 1_000).expiresAt).toBe(3_601_000)
	})

	it("survives a reload until it expires, then is removed", () => {
		const storage = new MemoryStorage()
		const session = sessionFromLogin(LOGIN, 0)
		saveSession(session, storage)

		expect(loadSession(storage, 3_599_999)).toEqual(session)
		expect(loadSession(storage, 3_600_000)).toBeNull()
		expect(storage.length).toBe(0)
	})

	it("ignores and removes unreadable or tampered data", () => {
		const storage = new MemoryStorage()
		for (const raw of [
			"not json",
			"null",
			'{"accessToken":"x"}',
			JSON.stringify({ ...LOGIN, user: { role: "ROOT" } }),
		]) {
			storage.setItem("eduflow.session", raw)
			expect(loadSession(storage, 0), raw).toBeNull()
			expect(storage.length, raw).toBe(0)
		}
	})

	it("is gone after a logout", () => {
		const storage = new MemoryStorage()
		saveSession(sessionFromLogin(LOGIN, 0), storage)
		clearSession(storage)
		expect(loadSession(storage, 0)).toBeNull()
	})
})
