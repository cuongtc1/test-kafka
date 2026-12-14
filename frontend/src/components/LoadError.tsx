import { CircleAlert, RotateCw } from "lucide-react"
import type { ReactNode } from "react"
import { Button } from "@/components/ui/button"
import type { ApiError } from "@/lib/api"

/**
 * Data could not be loaded. Shows the error's message (the backend's, or "cannot reach the server"). Retrying only
 * makes sense when the server did not answer properly (no answer, or a 5xx), not after a 404.
 */
export function LoadError({
	error,
	onRetry,
	children,
}: {
	error: ApiError
	onRetry?: () => void
	children?: ReactNode
}) {
	const retryable = error.status === 0 || error.status >= 500
	return (
		<div role="alert" className="flex flex-col items-center gap-3 rounded-xl border bg-card p-8 text-center">
			<CircleAlert className="size-8 text-destructive" />
			<p className="text-sm">{error.message}</p>
			<div className="flex gap-2">
				{retryable && onRetry && (
					<Button variant="outline" onClick={onRetry}>
						<RotateCw data-icon="inline-start" />
						Try again
					</Button>
				)}
				{children}
			</div>
		</div>
	)
}
