import { RotateCw, Send } from "lucide-react"
import { useState } from "react"
import { toast } from "sonner"
import { useAuth } from "@/auth/auth-context"
import { LoadError } from "@/components/LoadError"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Card, CardAction, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Skeleton } from "@/components/ui/skeleton"
import { message } from "@/i18n/messages"
import { ApiError } from "@/lib/api"
import { formatInstantDateTime } from "@/lib/format"
import { useApiGet } from "@/lib/useApiGet"
import { prettyValue, recordId, topicLabel } from "@/monitor/monitor"
import type { DeadLetter, ReplayResponse } from "@/monitor/types"

/**
 * Records that still failed after the retries, newest first, with the reason. Once the cause is fixed, "Replay" sends
 * one back to its topic (once: a replayed record shows when it was sent back).
 */
export function DeadLettersCard() {
	const { api } = useAuth()
	const list = useApiGet<DeadLetter[]>("/api/admin/dlt")
	const [replaying, setReplaying] = useState<string | null>(null)

	async function replay(dead: DeadLetter) {
		setReplaying(recordId(dead))
		try {
			const result = await api.post<ReplayResponse>(`/api/admin/dlt/${recordId(dead)}/replay`)
			toast.success(result.message)
		} catch (error) {
			toast.error(error instanceof ApiError ? error.message : message("common.error.unexpected"))
		} finally {
			setReplaying(null)
			list.reload()
		}
	}

	return (
		<Card>
			<CardHeader>
				<CardTitle>Dead letters</CardTitle>
				<CardDescription>
					Messages that still failed after 3 attempts, or could not even be read, moved to the DLT of their
					topic.
				</CardDescription>
				<CardAction>
					<Button variant="outline" size="sm" onClick={list.reload} disabled={list.loading}>
						<RotateCw data-icon="inline-start" />
						Refresh
					</Button>
				</CardAction>
			</CardHeader>
			<CardContent>
				{list.data === undefined ? (
					list.error ? (
						<LoadError error={list.error} onRetry={list.reload} />
					) : (
						<Skeleton className="h-24" />
					)
				) : list.data.length === 0 ? (
					<p className="text-sm text-muted-foreground">{message("event-monitor.info.noDeadLetters")}</p>
				) : (
					<ul className="flex flex-col gap-3">
						{list.data.map((dead) => (
							<DeadLetterItem
								key={recordId(dead)}
								dead={dead}
								busy={replaying === recordId(dead)}
								onReplay={() => replay(dead)}
							/>
						))}
					</ul>
				)}
			</CardContent>
		</Card>
	)
}

function DeadLetterItem({ dead, busy, onReplay }: { dead: DeadLetter; busy: boolean; onReplay: () => void }) {
	return (
		<li className="flex flex-col gap-2 rounded-lg border p-3 text-sm">
			<div className="flex flex-wrap items-center gap-2">
				<Badge className="bg-destructive/10 text-destructive">{topicLabel(dead.topic)}</Badge>
				<span className="font-medium">{dead.type ?? "Unreadable value"}</span>
				<span className="font-mono text-xs text-muted-foreground">
					p{dead.partition} #{dead.offset} · {formatInstantDateTime(dead.timestamp)}
				</span>
				<span className="ml-auto">
					{dead.replayedAt ? (
						<Badge className="bg-success text-success-foreground">
							Replayed {formatInstantDateTime(dead.replayedAt)}
						</Badge>
					) : (
						<Button size="sm" variant="outline" onClick={onReplay} disabled={busy}>
							<Send data-icon="inline-start" />
							Replay to {topicLabel(dead.originalTopic)}
						</Button>
					)}
				</span>
			</div>
			{dead.exceptionMessage && <p className="text-destructive">{dead.exceptionMessage}</p>}
			<details>
				<summary className="cursor-pointer text-xs text-muted-foreground">Value</summary>
				<pre className="mt-1 overflow-x-auto rounded bg-muted/50 p-2 font-mono text-xs whitespace-pre-wrap">
					{prettyValue(dead.value)}
				</pre>
			</details>
		</li>
	)
}
