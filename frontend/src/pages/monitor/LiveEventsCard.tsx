import { useState } from "react"
import { Badge } from "@/components/ui/badge"
import { Card, CardAction, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { message } from "@/i18n/messages"
import { formatInstantTime } from "@/lib/format"
import { cn } from "@/lib/utils"
import { prettyValue, recordId, topicLabel } from "@/monitor/monitor"
import type { MonitoredEvent } from "@/monitor/types"
import { type StreamStatus, useEventStream } from "@/monitor/useEventStream"

const STATUS = {
	connecting: { label: "Connecting", className: "bg-muted text-muted-foreground" },
	live: { label: "Live", className: "bg-success text-success-foreground" },
	reconnecting: { label: "Reconnecting", className: "bg-warning text-warning-foreground" },
	denied: { label: "Not allowed", className: "bg-destructive/10 text-destructive" },
} satisfies Record<StreamStatus, unknown>

/** Every record written to any topic, newest first, as it happens. Click one to see its value. */
export function LiveEventsCard() {
	const { events, status } = useEventStream("/api/admin/events/stream")
	const [open, setOpen] = useState<string | null>(null)

	return (
		<Card>
			<CardHeader>
				<CardTitle>Live events</CardTitle>
				<CardDescription>
					The last 200 records of every topic, pushed by the server (Server-Sent Events).
				</CardDescription>
				<CardAction>
					<Badge className={STATUS[status].className}>{STATUS[status].label}</Badge>
				</CardAction>
			</CardHeader>
			<CardContent>
				{events.length === 0 ? (
					<p className="text-sm text-muted-foreground">{message("event-monitor.info.noEvents")}</p>
				) : (
					<ul className="flex max-h-[28rem] flex-col overflow-y-auto rounded-lg border">
						{events.map((event) => {
							const id = recordId(event)
							return (
								<EventRow
									key={id}
									event={event}
									open={open === id}
									onToggle={() => setOpen(open === id ? null : id)}
								/>
							)
						})}
					</ul>
				)}
			</CardContent>
		</Card>
	)
}

function EventRow({ event, open, onToggle }: { event: MonitoredEvent; open: boolean; onToggle: () => void }) {
	return (
		<li className="border-b last:border-b-0">
			<button
				type="button"
				onClick={onToggle}
				aria-expanded={open}
				className="grid w-full grid-cols-[5rem_9rem_6rem_1fr] items-center gap-3 px-3 py-2 text-left text-sm hover:bg-accent"
			>
				<span className="font-mono text-xs text-muted-foreground">{formatInstantTime(event.timestamp)}</span>
				<span>
					<Badge
						className={cn(
							event.deadLetter
								? "bg-destructive/10 text-destructive"
								: "bg-secondary text-secondary-foreground",
						)}
					>
						{topicLabel(event.topic)}
					</Badge>
				</span>
				<span className="font-mono text-xs text-muted-foreground">
					p{event.partition} #{event.offset}
				</span>
				<span className={cn("truncate font-medium", event.type === null && "text-destructive")}>
					{event.type ?? "Unreadable value"}
				</span>
			</button>
			{open && (
				<div className="flex flex-col gap-1 bg-muted/50 px-3 py-2 text-xs">
					<span className="text-muted-foreground">
						key <span className="font-mono">{event.key ?? "(none)"}</span>
					</span>
					<pre className="overflow-x-auto font-mono whitespace-pre-wrap">{prettyValue(event.value)}</pre>
				</div>
			)}
		</li>
	)
}
