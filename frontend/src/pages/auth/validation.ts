import { message } from "@/i18n/messages"

/** Field name to the message shown under that field. */
export type FieldMessages = Partial<Record<string, string>>

export type LoginForm = { email: string; password: string }
export type RegisterForm = { fullName: string; email: string; password: string }

/** Same minimum as the backend's RegisterRequest; the maximum lengths are enforced by the inputs' maxLength. */
export const PASSWORD_MIN_LENGTH = 8

/**
 * Lenient on purpose: "something@something". The backend (@Email) has the final word; the client must never refuse
 * an address the backend would accept.
 */
const EMAIL = /^[^\s@]+@[^\s@]+$/

/**
 * Client-side checks give instant feedback, without a round trip. They mirror the backend rules but do not replace
 * them: the backend validates every request again and its field errors are shown the same way.
 */
export function validateLogin(form: LoginForm): FieldMessages {
	return clean({ email: required(form.email), password: required(form.password) })
}

export function validateRegister(form: RegisterForm): FieldMessages {
	return clean({
		fullName: required(form.fullName),
		email:
			required(form.email) ??
			(EMAIL.test(form.email.trim()) ? undefined : message("common.validation.invalidEmail")),
		password:
			required(form.password) ??
			(form.password.length < PASSWORD_MIN_LENGTH
				? message("register.validation.passwordTooShort", PASSWORD_MIN_LENGTH)
				: undefined),
	})
}

function required(value: string): string | undefined {
	return value.trim() === "" ? message("common.validation.required") : undefined
}

function clean(messages: FieldMessages): FieldMessages {
	return Object.fromEntries(Object.entries(messages).filter(([, text]) => text !== undefined))
}
