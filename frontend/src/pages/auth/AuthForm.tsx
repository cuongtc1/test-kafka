import type { FormEventHandler, ReactNode } from "react"
import { Button } from "@/components/ui/button"

type AuthFormProps = {
	title: string
	description: string
	submitLabel: string
	submitting: boolean
	onSubmit: FormEventHandler<HTMLFormElement>
	/** The fields. */
	children: ReactNode
	/** Under the button: the way to the other page. */
	footer: ReactNode
}

/** What SCR01 and SCR02 share: title, larger fields than elsewhere, one wide button. */
export function AuthForm({ title, description, submitLabel, submitting, onSubmit, children, footer }: AuthFormProps) {
	return (
		<>
			<h1 className="font-heading text-4xl font-bold tracking-tight">{title}</h1>
			<p className="mt-2 text-muted-foreground">{description}</p>
			<form
				onSubmit={onSubmit}
				noValidate
				className="mt-8 flex flex-col gap-5 [&_input]:h-11 [&_input]:bg-card [&_input]:px-3"
			>
				{children}
				<Button type="submit" className="mt-1 h-11 text-base" disabled={submitting}>
					{submitLabel}
				</Button>
			</form>
			<div className="mt-6 flex flex-col gap-6 text-sm text-muted-foreground">{footer}</div>
		</>
	)
}
