import { describe, expect, it } from "vitest"
import { validateLogin, validateRegister } from "./validation"

describe("validateLogin", () => {
	it("only requires both fields", () => {
		expect(validateLogin({ email: " ", password: "" })).toEqual({
			email: "This field is required.",
			password: "This field is required.",
		})
		expect(validateLogin({ email: "not-an-email", password: "x" })).toEqual({})
	})
})

describe("validateRegister", () => {
	const valid = { fullName: "Hoa Dang", email: "hoa.dang@example.com", password: "Secret123" }

	it("accepts a complete form", () => {
		expect(validateRegister(valid)).toEqual({})
	})

	it("reports every missing field at once", () => {
		expect(Object.keys(validateRegister({ fullName: "", email: "", password: "" }))).toEqual([
			"fullName",
			"email",
			"password",
		])
	})

	it("checks the email shape loosely, like the backend", () => {
		expect(validateRegister({ ...valid, email: "hoa.dang" }).email).toBe("Please enter a valid email address.")
		expect(validateRegister({ ...valid, email: "hoa@localhost" })).toEqual({})
	})

	it("asks for at least 8 characters of password", () => {
		expect(validateRegister({ ...valid, password: "Short1" }).password).toBe("Must be at least 8 characters.")
		expect(validateRegister({ ...valid, password: "12345678" })).toEqual({})
	})
})
