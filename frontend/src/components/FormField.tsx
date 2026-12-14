import type { ComponentProps, ReactNode } from "react"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { fieldAria } from "./fieldAria"

type FieldProps = {
	id: string
	label: string
	/** Shown in red under the control (client-side check or backend field error). */
	error?: string
	/** Shown in grey under the control when there is no error. */
	hint?: ReactNode
	children: ReactNode
}

/**
 * Label, control and message. The control itself must carry `id`, plus `aria-invalid` and `aria-describedby` from
 * fieldAria(), so screen readers announce the error.
 */
export function Field({ id, label, error, hint, children }: FieldProps) {
	return (
		<div className="flex flex-col gap-1.5">
			<Label htmlFor={id}>{label}</Label>
			{children}
			{error ? (
				<p id={`${id}-error`} className="text-sm text-destructive">
					{error}
				</p>
			) : (
				hint && (
					<p id={`${id}-hint`} className="text-sm text-muted-foreground">
						{hint}
					</p>
				)
			)}
		</div>
	)
}

type FormFieldProps = ComponentProps<typeof Input> & Omit<FieldProps, "children">

/** The common case: a labelled text input. */
export function FormField({ id, label, error, hint, ...input }: FormFieldProps) {
	return (
		<Field id={id} label={label} error={error} hint={hint}>
			<Input id={id} name={id} {...fieldAria(id, error, hint)} {...input} />
		</Field>
	)
}
