import { PageHeader } from "@/components/PageHeader"
import { ConsumerLagCard } from "./ConsumerLagCard"
import { DeadLettersCard } from "./DeadLettersCard"
import { FailureRateCard } from "./FailureRateCard"
import { LiveEventsCard } from "./LiveEventsCard"

/**
 * SCR10 Kafka monitor: what flows through the topics right now, how far each consumer is behind, what ended on a
 * Dead Letter Topic, and the payment failure rate to provoke the compensation path.
 */
export function EventMonitorPage() {
	return (
		<div className="flex flex-col gap-6">
			<PageHeader title="Kafka monitor" />
			<div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_22rem]">
				<LiveEventsCard />
				<FailureRateCard />
			</div>
			<ConsumerLagCard />
			<DeadLettersCard />
		</div>
	)
}
