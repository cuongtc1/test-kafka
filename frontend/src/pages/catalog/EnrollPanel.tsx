import { useEffect, useRef, useState } from "react"
import { Link } from "react-router"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { EnrollmentStatusBadge } from "@/enrollments/EnrollmentStatusBadge"
import { JourneyLine } from "@/enrollments/JourneyLine"
import type { MyEnrollment } from "@/enrollments/types"
import { usePollWhile } from "@/enrollments/usePollWhile"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { useApiGet } from "@/lib/useApiGet"

/**
 * SCR04's enrollment block: the Enroll button, replaced by the journey of the student's latest enrollment in this
 * course once there is one. The backend answers the click with 202 and a PENDING enrollment; the saga decides later,
 * so the block asks again every second until it is CONFIRMED or CANCELLED.
 *
 * A cancelled enrollment shows its reason and lets the student try again.
 *
 * @param onSettled called when a pending enrollment ends: a seat was taken or released, the page reloads its count
 */
export function EnrollPanel({
	courseId,
	title,
	full,
	onSettled,
}: {
	courseId: string
	title: string
	full: boolean
	onSettled: () => void
}) {
	const { api } = useAuth()
	const mine = useApiGet<MyEnrollment[]>(`/api/enrollments/mine?courseId=${encodeURIComponent(courseId)}`)
	const latest = mine.data?.[0]
	const pending = latest?.status === "PENDING"
	usePollWhile(pending, mine)
	useOnEnd(pending, onSettled)
	const [sending, setSending] = useState(false)

	async function enroll() {
		setSending(true)
		try {
			await api.post("/api/enrollments", { courseId })
			toast.success(message("course-detail.success.enrollRequested", title))
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			toast.error(error.message) // e.g. "You are already enrolled in this course."
		} finally {
			setSending(false)
			mine.reload() // the new PENDING enrollment (or the one that was already there) replaces the button
		}
	}

	if (mine.data === undefined && !mine.error) {
		return <Skeleton className="h-10 rounded-lg" />
	}
	if (latest === undefined || latest.status === "CANCELLED") {
		return (
			<div className="flex flex-col gap-4">
				{latest && <Status enrollment={latest} />}
				<Button className="h-11 text-base" disabled={full || sending || mine.loading} onClick={enroll}>
					{full ? "Full" : sending ? "Enrolling..." : latest ? "Enroll again" : "Enroll"}
				</Button>
			</div>
		)
	}
	return <Status enrollment={latest} />
}

function Status({ enrollment }: { enrollment: MyEnrollment }) {
	return (
		<div className="flex flex-col items-start gap-3 text-sm">
			<div className="flex w-full flex-wrap items-center justify-between gap-2">
				<h2 className="font-heading text-lg font-bold">Your journey</h2>
				<EnrollmentStatusBadge status={enrollment.status} />
			</div>
			<JourneyLine enrollment={enrollment} className="-mx-3 my-1 self-stretch" />
			{enrollment.status === "PENDING" && (
				<p className="text-muted-foreground">{message("my-enrollments.info.processing")}</p>
			)}
			{enrollment.status === "CANCELLED" && enrollment.reason && (
				<p className="text-destructive">{enrollment.reason}</p>
			)}
			<Link to="/my-courses" className="font-medium text-primary hover:underline">
				See all my courses
			</Link>
		</div>
	)
}

/** Calls `onEnd` once `active` turns from true to false. */
function useOnEnd(active: boolean, onEnd: () => void) {
	const wasActive = useRef(active)
	useEffect(() => {
		if (wasActive.current && !active) {
			onEnd()
		}
		wasActive.current = active
	}, [active, onEnd])
}
