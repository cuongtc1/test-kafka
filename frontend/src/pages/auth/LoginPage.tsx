import { useState, type FormEvent } from "react"
import { Link, useLocation } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import type { LoginResponse } from "@/auth/session"
import { FormField } from "@/components/FormField"
import { ApiError, fieldMessages } from "@/lib/api"
import { AuthForm } from "./AuthForm"
import { validateLogin, type FieldMessages } from "./validation"

/** SCR01. On success the session is stored and the PublicOnly guard moves on to the requested page, or home. */
export function LoginPage() {
	const { api, signIn } = useAuth()
	const location = useLocation()
	// Filled in after a sign-up, so the new student only types the password
	const [email, setEmail] = useState((location.state as { email?: string } | null)?.email ?? "")
	const [password, setPassword] = useState("")
	const [errors, setErrors] = useState<FieldMessages>({})
	const [submitting, setSubmitting] = useState(false)

	async function submit(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		const form = { email: email.trim(), password }
		const invalid = validateLogin(form)
		setErrors(invalid)
		if (Object.keys(invalid).length > 0) {
			return
		}
		setSubmitting(true)
		try {
			signIn(await api.post<LoginResponse>("/api/auth/login", form))
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			setErrors(fieldMessages(error))
			if (error.fieldErrors.length === 0) {
				toast.error(error.message) // e.g. "Incorrect email or password."
			}
			setSubmitting(false)
		}
	}

	return (
		<AuthForm
			title="Log in"
			description="Welcome back. Log in to see your courses."
			submitLabel={submitting ? "Logging in..." : "Log in"}
			submitting={submitting}
			onSubmit={submit}
			footer={
				<>
					<p>
						New here?{" "}
						<Link to="/register" className="font-medium text-primary hover:underline">
							Create an account
						</Link>
					</p>
					{import.meta.env.DEV && <DemoAccounts />}
				</>
			}
		>
			<FormField
				id="email"
				label="Email"
				type="email"
				autoComplete="username"
				value={email}
				onChange={(event) => setEmail(event.target.value)}
				error={errors.email}
				autoFocus={email === ""}
			/>
			<FormField
				id="password"
				label="Password"
				type="password"
				autoComplete="current-password"
				value={password}
				onChange={(event) => setPassword(event.target.value)}
				error={errors.password}
				autoFocus={email !== ""}
			/>
		</AuthForm>
	)
}

/** Development builds only: the seed accounts (password Passw0rd!), so nobody has to look them up. */
function DemoAccounts() {
	return (
		<p className="rounded-lg bg-muted px-3 py-2 text-xs text-muted-foreground">
			Dev seed: <code>admin@eduflow.local</code> or <code>student1@eduflow.local</code>, password{" "}
			<code>Passw0rd!</code>
		</p>
	)
}
