import type { ComponentProps, ReactNode } from "react"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"

type FormFieldProps = ComponentProps<typeof Input> & {
	id: string
	label: string
	/** Shown in red under the input; also marks the input invalid for screen readers. */
	error?: string
	/** Shown in grey under the input when there is no error. */
	hint?: ReactNode
}

/** A labelled input with its error message (client-side check or backend field error). */
export function FormField({ id, label, error, hint, ...input }: FormFieldProps) {
	const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined
	return (
		<div className="flex flex-col gap-1.5">
			<Label htmlFor={id}>{label}</Label>
			<Input
				id={id}
				name={id}
				aria-invalid={error ? true : undefined}
				aria-describedby={describedBy}
				{...input}
			/>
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
