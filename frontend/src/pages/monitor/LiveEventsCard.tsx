import { useState } from "react"
import { Badge } from "@/components/ui/badge"
import { Panel } from "@/components/Panel"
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
	denied: { label: "Not allowed", className: "bg-destructive text-destructive-foreground" },
} satisfies Record<StreamStatus, unknown>

/** Every record written to any topic, newest first, as it happens. Click one to see its value. */
export function LiveEventsCard() {
	const { events, status } = useEventStream("/api/admin/events/stream")
	const [open, setOpen] = useState<string | null>(null)

	return (
		<Panel
			board
			title="Live events"
			description="The last 200 records of every topic, pushed by the server (Server-Sent Events)."
			action={<Badge className={STATUS[status].className}>{STATUS[status].label}</Badge>}
		>
			{events.length === 0 ? (
				<p className="text-sm">{message("event-monitor.info.noEvents")}</p>
			) : (
				<div>
					<div
						className={cn(COLUMNS, "hidden border-b border-primary-foreground/25 text-xs md:grid")}
						aria-hidden
					>
						<span>Time</span>
						<span>Event</span>
						<span>Topic</span>
						<span>Partition</span>
					</div>
					<ul className="flex max-h-[28rem] flex-col overflow-y-auto">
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
				</div>
			)}
		</Panel>
	)
}

/** Shared by the header and the rows. On a phone: time and event, then topic and partition below. */
const COLUMNS = "grid grid-cols-[5rem_1fr] gap-x-3 gap-y-0.5 px-2 py-2 md:grid-cols-[5rem_1fr_9rem_6rem]"

function EventRow({ event, open, onToggle }: { event: MonitoredEvent; open: boolean; onToggle: () => void }) {
	return (
		<li className="animate-in border-b border-primary-foreground/15 duration-500 fade-in slide-in-from-top-2 last:border-b-0 motion-reduce:animate-none">
			<button
				type="button"
				onClick={onToggle}
				aria-expanded={open}
				className={cn(
					COLUMNS,
					"w-full items-baseline rounded-lg text-left text-sm outline-none hover:bg-primary-foreground/10 focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-inset",
				)}
			>
				<span className="font-mono text-xs">{formatInstantTime(event.timestamp)}</span>
				<span className="truncate font-heading text-base font-bold text-brand">
					{event.type ?? "Unreadable value"}
				</span>
				<span className="max-md:col-start-2">
					{event.deadLetter ? (
						<Badge className="bg-destructive text-destructive-foreground">{topicLabel(event.topic)}</Badge>
					) : (
						topicLabel(event.topic)
					)}
				</span>
				<span className="font-mono text-xs max-md:col-start-2">
					p{event.partition} #{event.offset}
				</span>
			</button>
			{open && (
				<div className="mb-2 flex flex-col gap-1 rounded-lg bg-card px-3 py-2 text-xs text-card-foreground">
					<span className="text-muted-foreground">
						key <span className="font-mono break-all">{event.key ?? "(none)"}</span>
					</span>
					<pre className="overflow-x-auto font-mono whitespace-pre-wrap">{prettyValue(event.value)}</pre>
				</div>
			)}
		</li>
	)
}
