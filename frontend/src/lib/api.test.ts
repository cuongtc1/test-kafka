import { describe, expect, it, vi } from "vitest"
import { messages } from "@/i18n/messages"
import { ApiError, createApiClient, fieldMessages } from "./api"

function json(status: number, body: unknown): Response {
	return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } })
}

function client(answer: () => Promise<Response>, token: string | null = "t0ken") {
	const fetchFn = vi.fn((_path: string, _init?: RequestInit) => answer())
	const onUnauthorized = vi.fn()
	const api = createApiClient({ getToken: () => token, onUnauthorized, fetch: fetchFn as unknown as typeof fetch })
	return { api, fetchFn, onUnauthorized }
}

async function failure(promise: Promise<unknown>): Promise<ApiError> {
	try {
		await promise
	} catch (error) {
		if (error instanceof ApiError) {
			return error
		}
		throw error
	}
	throw new Error("expected the call to fail")
}

describe("createApiClient", () => {
	it("sends the token and a JSON body, and returns the JSON answer", async () => {
		const { api, fetchFn } = client(async () => json(201, { id: "c1" }))

		await expect(api.post("/api/admin/courses", { title: "Kafka" })).resolves.toEqual({ id: "c1" })

		const [path, init] = fetchFn.mock.calls[0]
		expect(path).toBe("/api/admin/courses")
		expect(init?.method).toBe("POST")
		expect(init?.headers).toMatchObject({ Authorization: "Bearer t0ken", "Content-Type": "application/json" })
		expect(init?.body).toBe('{"title":"Kafka"}')
	})

	it("sends no Authorization header without a token", async () => {
		const { api, fetchFn } = client(async () => json(200, []), null)
		await api.get("/api/auth/whatever")
		expect(fetchFn.mock.calls[0][1]?.headers).not.toHaveProperty("Authorization")
	})

	it("turns the backend error into an ApiError with its message", async () => {
		const { api } = client(async () =>
			json(400, {
				status: 400,
				messageKey: "common.error.validationFailed",
				message: "Some fields are invalid.",
				fieldErrors: [{ field: "title", messageKey: "common.validation.required", message: "Required." }],
			}),
		)

		const error = await failure(api.get("/api/courses"))
		expect(error).toMatchObject({ status: 400, messageKey: "common.error.validationFailed" })
		expect(error.message).toBe("Some fields are invalid.")
		expect(error.fieldErrors).toHaveLength(1)
	})

	it("lists the first field error of each field", () => {
		const error = new ApiError(400, "common.error.validationFailed", "Invalid", [
			{ field: "password", messageKey: "common.validation.tooLong", message: "Too long." },
			{ field: "password", messageKey: "common.validation.required", message: "Required." },
			{ field: "email", messageKey: null, message: "Bad email." },
		])
		expect(fieldMessages(error)).toEqual({ password: "Too long.", email: "Bad email." })
	})

	it("reports a 401 so the session can end", async () => {
		const { api, onUnauthorized } = client(async () =>
			json(401, { status: 401, messageKey: "common.error.unauthorized", message: "Please log in again." }),
		)
		await failure(api.get("/api/courses"))
		expect(onUnauthorized).toHaveBeenCalledOnce()
	})

	it("explains a server that cannot be reached", async () => {
		const offline = client(async () => {
			throw new TypeError("Failed to fetch")
		})
		const proxyError = client(async () => new Response("Error occurred while trying to proxy", { status: 500 }))

		for (const { api } of [offline, proxyError]) {
			const error = await failure(api.get("/api/courses"))
			expect(error.messageKey).toBe("common.error.network")
			expect(error.message).toBe(messages["common.error.network"])
		}
	})

	it("falls back to a generic message for an unexpected answer", async () => {
		const { api } = client(async () => new Response("<html>teapot</html>", { status: 418 }))
		const error = await failure(api.get("/api/courses"))
		expect(error).toMatchObject({ status: 418, messageKey: "common.error.unexpected" })
	})
})
