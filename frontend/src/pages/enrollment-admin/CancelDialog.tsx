import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import {
	AlertDialog,
	AlertDialogAction,
	AlertDialogCancel,
	AlertDialogContent,
	AlertDialogDescription,
	AlertDialogFooter,
	AlertDialogHeader,
	AlertDialogTitle,
} from "@/components/ui/alert-dialog"
import type { AdminEnrollment } from "@/enrollments/admin"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"

/** Asks before cancelling a pending enrollment, then does it. `enrollment` null: closed. */
export function CancelDialog({
	enrollment,
	courseTitle,
	onClose,
	onDone,
}: {
	enrollment: AdminEnrollment | null
	courseTitle: string | null
	onClose: () => void
	/** Called after a success and after a refusal: either way the row shown is out of date. */
	onDone: () => void
}) {
	const { api } = useAuth()
	const student = enrollment?.studentName ?? "an unknown student"

	async function cancel(id: string) {
		try {
			await api.post<void>(`/api/admin/enrollments/${id}/cancel`)
			toast.success(message("enrollment-admin.success.cancelled", student))
		} catch (error) {
			if (!(error instanceof ApiError)) {
				throw error
			}
			toast.error(error.message) // e.g. the saga ended in the meantime
		}
		onDone()
	}

	return (
		<AlertDialog open={enrollment !== null} onOpenChange={(open) => !open && onClose()}>
			<AlertDialogContent>
				<AlertDialogHeader>
					<AlertDialogTitle>Cancel this enrollment?</AlertDialogTitle>
					<AlertDialogDescription>
						{message("enrollment-admin.confirm.cancel", student, courseTitle ?? "an unavailable course")}
					</AlertDialogDescription>
				</AlertDialogHeader>
				<AlertDialogFooter>
					<AlertDialogCancel>Keep it</AlertDialogCancel>
					<AlertDialogAction variant="destructive" onClick={() => enrollment && cancel(enrollment.id)}>
						Cancel enrollment
					</AlertDialogAction>
				</AlertDialogFooter>
			</AlertDialogContent>
		</AlertDialog>
	)
}
