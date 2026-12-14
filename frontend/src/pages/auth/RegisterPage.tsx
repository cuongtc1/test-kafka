import { useState, type FormEvent } from "react"
import { Link, useNavigate } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { FormField } from "@/components/FormField"
import { Button } from "@/components/ui/button"
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card"
import { ApiError, fieldMessages } from "@/lib/api"
import { PASSWORD_MIN_LENGTH, validateRegister, type FieldMessages } from "./validation"

/** Answer of POST /api/auth/register: no token, the student logs in next. */
type RegisterResponse = { id: string; email: string; fullName: string; messageKey: string; message: string }

/** SCR02. Every new account is a student. */
export function RegisterPage() {
	const { api } = useAuth()
	const navigate = useNavigate()
	const [fullName, setFullName] = useState("")
	const [email, setEmail] = useState("")
	const [password, setPassword] = useState("")
	const [errors, setErrors] = useState<FieldMessages>({})
	const [submitting, setSubmitting] = useState(false)

	async function submit(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		const form = { fullName: fullName.trim(), email: email.trim(), password }
		const invalid = validateRegister(form)
		setErrors(invalid)
		if (Object.keys(invalid).length > 0) {
			return
		}
		setSubmitting(true)
		try {
			const created = await api.post<RegisterResponse>("/api/auth/register", form)
			toast.success(created.message) // the backend's text, shown as-is
			navigate("/login", { state: { email: created.email } })
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			setErrors(fieldMessages(error))
			if (error.fieldErrors.length === 0) {
				toast.error(error.message) // e.g. "The email ... is already in use."
			}
			setSubmitting(false)
		}
	}

	return (
		<Card>
			<CardHeader>
				<CardTitle className="text-xl">Create your account</CardTitle>
				<CardDescription>Sign up as a student to enroll in courses.</CardDescription>
			</CardHeader>
			<form onSubmit={submit} noValidate>
				<CardContent className="flex flex-col gap-4">
					<FormField
						id="fullName"
						label="Full name"
						autoComplete="name"
						maxLength={100}
						value={fullName}
						onChange={(event) => setFullName(event.target.value)}
						error={errors.fullName}
						autoFocus
					/>
					<FormField
						id="email"
						label="Email"
						type="email"
						autoComplete="email"
						maxLength={254}
						value={email}
						onChange={(event) => setEmail(event.target.value)}
						error={errors.email}
					/>
					<FormField
						id="password"
						label="Password"
						type="password"
						autoComplete="new-password"
						maxLength={72}
						value={password}
						onChange={(event) => setPassword(event.target.value)}
						error={errors.password}
						hint={`At least ${PASSWORD_MIN_LENGTH} characters.`}
					/>
				</CardContent>
				<CardFooter className="mt-6 flex flex-col gap-3">
					<Button type="submit" className="w-full" disabled={submitting}>
						{submitting ? "Creating your account..." : "Sign up"}
					</Button>
					<p className="text-sm text-muted-foreground">
						Already have an account?{" "}
						<Link to="/login" className="font-medium text-primary hover:underline">
							Log in
						</Link>
					</p>
				</CardFooter>
			</form>
		</Card>
	)
}
