import type { ReactNode } from "react"

/** The accessibility attributes linking a control to its Field message. */
export function fieldAria(id: string, error?: string, hint?: ReactNode) {
	return {
		"aria-invalid": error ? true : undefined,
		"aria-describedby": error ? `${id}-error` : hint ? `${id}-hint` : undefined,
	}
}
