import { type FormEvent, useState } from "react"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { Field } from "@/components/FormField"
import { fieldAria } from "@/components/fieldAria"
import { LoadError } from "@/components/LoadError"
import { Button } from "@/components/ui/button"
import { Panel } from "@/components/Panel"
import { Input } from "@/components/ui/input"
import { Skeleton } from "@/components/ui/skeleton"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { useApiGet } from "@/lib/useApiGet"
import { percentFromRate, rateFromPercent } from "@/monitor/monitor"
import type { FailureRate } from "@/monitor/types"

const PATH = "/api/admin/payments/failure-rate"

/** The share of simulated payments that fail (payment-service): raise it to watch the compensation path. */
export function FailureRateCard() {
	const current = useApiGet<FailureRate>(PATH)
	return (
		<Panel
			title="Payment failure rate"
			description="Share of simulated payments that fail. A failed payment releases the seat and cancels the enrollment."
		>
			{current.data ? (
				<RateForm key={current.data.updatedAt} rate={current.data.failureRate} onSaved={current.reload} />
			) : current.error ? (
				<LoadError error={current.error} onRetry={current.reload} />
			) : (
				<Skeleton className="h-16" />
			)}
		</Panel>
	)
}

function RateForm({ rate, onSaved }: { rate: number; onSaved: () => void }) {
	const { api } = useAuth()
	const [percent, setPercent] = useState(percentFromRate(rate))
	const [error, setError] = useState<string>()
	const [saving, setSaving] = useState(false)

	async function save(event: FormEvent) {
		event.preventDefault()
		const failureRate = rateFromPercent(percent)
		if (failureRate === null) {
			setError(message("event-monitor.validation.percent"))
			return
		}
		setSaving(true)
		try {
			await api.put<FailureRate>(PATH, { failureRate })
			toast.success(message("event-monitor.success.failureRateSaved", percent.trim()))
			setError(undefined)
			onSaved()
		} catch (failure) {
			setError(failure instanceof ApiError ? failure.message : message("common.error.unexpected"))
		} finally {
			setSaving(false)
		}
	}

	return (
		<form onSubmit={save} className="flex flex-col gap-4" noValidate>
			<input
				type="range"
				min={0}
				max={100}
				aria-label="Failure rate"
				className="h-6 w-full cursor-pointer accent-primary"
				value={rateFromPercent(percent) === null ? percentFromRate(rate) : percent}
				onChange={(event) => setPercent(event.target.value)}
			/>
			<Field id="failure-rate" label="Failure rate (%)" error={error}>
				<div className="flex gap-2">
					<Input
						id="failure-rate"
						inputMode="numeric"
						className="h-10 px-3"
						value={percent}
						onChange={(event) => setPercent(event.target.value)}
						{...fieldAria("failure-rate", error)}
					/>
					<Button type="submit" className="h-10 px-5" disabled={saving}>
						Save
					</Button>
				</div>
			</Field>
		</form>
	)
}
