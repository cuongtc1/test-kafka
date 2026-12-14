import { describe, expect, it } from "vitest"
import { accessTo, homePath } from "./access"
import type { Role, Session } from "./session"

function session(role: Role): Session {
	return { accessToken: "t", expiresAt: Number.MAX_SAFE_INTEGER, user: { id: "u", email: "e", fullName: "n", role } }
}

describe("access", () => {
	it("sends each role to its own start page", () => {
		expect(homePath("STUDENT")).toBe("/courses")
		expect(homePath("ADMIN")).toBe("/admin")
	})

	it("asks a visitor to log in", () => {
		expect(accessTo("STUDENT", null)).toEqual({ kind: "login" })
		expect(accessTo("ADMIN", null)).toEqual({ kind: "login" })
	})

	it("lets a role open its own pages", () => {
		expect(accessTo("STUDENT", session("STUDENT"))).toEqual({ kind: "allow" })
		expect(accessTo("ADMIN", session("ADMIN"))).toEqual({ kind: "allow" })
	})

	it("sends a role back home from the pages of the other role", () => {
		expect(accessTo("ADMIN", session("STUDENT"))).toEqual({ kind: "redirect", to: "/courses" })
		expect(accessTo("STUDENT", session("ADMIN"))).toEqual({ kind: "redirect", to: "/admin" })
	})
})
