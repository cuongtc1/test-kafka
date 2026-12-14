import { message } from "@/i18n/messages"

/** A field error of the backend's ApiErrorResponse (Bean Validation). */
export type FieldError = { field: string; messageKey: string | null; message: string }

/**
 * A failed call. `message` is ready to show: the backend's own text, or a frontend message when the backend could
 * not answer (status 0 = no answer at all). `messageKey` lets the code react to a specific error.
 */
export class ApiError extends Error {
	readonly status: number
	readonly messageKey: string
	readonly fieldErrors: FieldError[]

	constructor(status: number, messageKey: string, text: string, fieldErrors: FieldError[] = []) {
		super(text)
		this.name = "ApiError"
		this.status = status
		this.messageKey = messageKey
		this.fieldErrors = fieldErrors
	}
}

/** Field name to the message shown under that field (a client-side check or a backend field error). */
export type FieldMessages = Partial<Record<string, string>>

/** The backend's field errors as FieldMessages (the first one per field), for display under each input. */
export function fieldMessages(error: ApiError): FieldMessages {
	const result: FieldMessages = {}
	for (const { field, message: text } of error.fieldErrors) {
		result[field] ??= text
	}
	return result
}

export type ApiClientOptions = {
	/** The access token to send, if any. Read on every call, so a new login is picked up at once. */
	getToken: () => string | null
	/** Called on 401: the token is missing, expired or invalid. Login failures are 400, not 401. */
	onUnauthorized: () => void
	fetch?: typeof fetch
}

export type ApiClient = {
	get<T>(path: string): Promise<T>
	post<T>(path: string, body?: unknown): Promise<T>
	put<T>(path: string, body?: unknown): Promise<T>
}

/** A small JSON client for /api/... (same origin: the Vite dev proxy forwards to the services). */
export function createApiClient({ getToken, onUnauthorized, fetch: fetchFn = fetch }: ApiClientOptions): ApiClient {
	async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
		const headers: Record<string, string> = { Accept: "application/json" }
		const token = getToken()
		if (token !== null) {
			headers.Authorization = `Bearer ${token}`
		}
		if (body !== undefined) {
			headers["Content-Type"] = "application/json"
		}

		let response: Response
		try {
			response = await fetchFn(path, {
				method,
				headers,
				body: body === undefined ? undefined : JSON.stringify(body),
			})
		} catch {
			throw new ApiError(0, "common.error.network", message("common.error.network"))
		}

		if (response.status === 401) {
			onUnauthorized()
		}
		if (!response.ok) {
			throw await toApiError(response)
		}
		return (response.status === 204 ? undefined : await response.json()) as T
	}

	return {
		get: (path) => request("GET", path),
		post: (path, body) => request("POST", path, body),
		put: (path, body) => request("PUT", path, body),
	}
}

/**
 * Reads the backend's ApiErrorResponse. A 5xx that is not one comes from the proxy, not from a service (the service
 * is down or still starting): shown as "cannot reach the server". Anything else becomes a generic error.
 */
async function toApiError(response: Response): Promise<ApiError> {
	try {
		const error = (await response.json()) as { messageKey?: unknown; message?: unknown; fieldErrors?: FieldError[] }
		if (typeof error.messageKey === "string" && typeof error.message === "string") {
			return new ApiError(response.status, error.messageKey, error.message, error.fieldErrors ?? [])
		}
	} catch {
		// not JSON
	}
	const key = response.status >= 500 ? "common.error.network" : "common.error.unexpected"
	return new ApiError(response.status, key, message(key))
}
