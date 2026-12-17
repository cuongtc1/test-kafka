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
			<h1 className="font-heading text-2xl font-semibold">Kafka monitor</h1>
			<div className="grid items-start gap-6 xl:grid-cols-[1fr_22rem]">
				<LiveEventsCard />
				<FailureRateCard />
			</div>
			<ConsumerLagCard />
			<DeadLettersCard />
		</div>
	)
}
