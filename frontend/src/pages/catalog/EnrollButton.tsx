import { useState } from "react"
import { Link } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { Button } from "@/components/ui/button"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"

type State = "idle" | "sending" | "requested"

/**
 * SCR04's Enroll button. The backend answers 202 at once with a PENDING enrollment; whether a seat and the payment
 * follow is decided later by the saga. Until "My courses" shows that live (step 5.6), the button only says the request
 * was received.
 */
export function EnrollButton({ courseId, title, full }: { courseId: string; title: string; full: boolean }) {
	const { api } = useAuth()
	const [state, setState] = useState<State>("idle")

	async function enroll() {
		setState("sending")
		try {
			await api.post("/api/enrollments", { courseId })
			toast.success(message("course-detail.success.enrollRequested", title))
			setState("requested")
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			toast.error(error.message) // e.g. "You are already enrolled in this course."
			setState(error.status === 409 ? "requested" : "idle")
		}
	}

	if (state === "requested") {
		return (
			<>
				<Button size="lg" variant="secondary" disabled>
					Enrollment requested
				</Button>
				<p className="text-xs text-muted-foreground">
					Follow it in{" "}
					<Link to="/my-courses" className="font-medium text-primary hover:underline">
						My courses
					</Link>
					.
				</p>
			</>
		)
	}
	return (
		<Button size="lg" disabled={full || state === "sending"} onClick={enroll}>
			{full ? "Full" : state === "sending" ? "Enrolling..." : "Enroll"}
		</Button>
	)
}
