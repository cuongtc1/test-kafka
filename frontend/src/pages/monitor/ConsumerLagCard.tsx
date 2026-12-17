import { LoadError } from "@/components/LoadError"
import { Badge } from "@/components/ui/badge"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Skeleton } from "@/components/ui/skeleton"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { usePollWhile } from "@/enrollments/usePollWhile"
import { useApiGet } from "@/lib/useApiGet"
import { cn } from "@/lib/utils"
import { LAG_POLL_MS, topicLabel } from "@/monitor/monitor"
import type { GroupLag } from "@/monitor/types"

/**
 * Consumer lag per group and topic, asked again every 5 seconds. Stop a service and its group turns EMPTY while its
 * lag grows with each new event; start it again and the lag drains back to 0.
 */
export function ConsumerLagCard() {
	const groups = useApiGet<GroupLag[]>("/api/admin/kafka/consumer-lag")
	usePollWhile(true, groups, LAG_POLL_MS)
	return (
		<Card>
			<CardHeader>
				<CardTitle>Consumer lag</CardTitle>
				<CardDescription>
					Records written but not processed yet, per consumer group: end offset minus committed offset.
				</CardDescription>
			</CardHeader>
			<CardContent>
				{groups.data ? (
					<Table>
						<TableHeader>
							<TableRow>
								<TableHead>Group</TableHead>
								<TableHead>State</TableHead>
								<TableHead>Topic</TableHead>
								<TableHead>Partitions</TableHead>
								<TableHead className="text-right">Lag</TableHead>
							</TableRow>
						</TableHeader>
						<TableBody>
							{groups.data.flatMap((group) =>
								group.topics.map((topic, index) => (
									<TableRow key={`${group.groupId}/${topic.topic}`}>
										<TableCell className="font-medium">{index === 0 && group.groupId}</TableCell>
										<TableCell>{index === 0 && <GroupState group={group} />}</TableCell>
										<TableCell>{topicLabel(topic.topic)}</TableCell>
										<TableCell className="font-mono text-xs text-muted-foreground">
											{topic.partitions
												.map((p) => `p${p.partition}: ${p.committed}/${p.end}`)
												.join("  ")}
										</TableCell>
										<TableCell
											className={cn(
												"text-right font-semibold tabular-nums",
												topic.lag > 0 && "text-warning",
											)}
										>
											{topic.lag}
										</TableCell>
									</TableRow>
								)),
							)}
						</TableBody>
					</Table>
				) : groups.error ? (
					<LoadError error={groups.error} onRetry={groups.reload} />
				) : (
					<Skeleton className="h-40" />
				)}
			</CardContent>
		</Card>
	)
}

function GroupState({ group }: { group: GroupLag }) {
	const stable = group.state === "STABLE"
	return (
		<Badge
			className={stable ? "bg-success text-success-foreground" : "bg-warning text-warning-foreground"}
			title={`${group.members} member(s)`}
		>
			{group.state}
		</Badge>
	)
}
