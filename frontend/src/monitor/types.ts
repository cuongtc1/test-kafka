/** One Kafka record of the live stream (notification-service's MonitoredEvent). */
export type MonitoredEvent = {
	topic: string
	partition: number
	offset: number
	key: string | null
	/** The envelope's event type; null when the value is not an envelope (a poison message). */
	type: string | null
	eventId: string | null
	timestamp: string
	deadLetter: boolean
	/** The raw value, as sent. */
	value: string | null
}

export type PartitionLag = { partition: number; committed: number; end: number; lag: number }
export type TopicLag = { topic: string; lag: number; partitions: PartitionLag[] }
/** One consumer group of GET /api/admin/kafka/consumer-lag. `state` is Kafka's: STABLE, EMPTY... */
export type GroupLag = { groupId: string; state: string; members: number; lag: number; topics: TopicLag[] }

export type DeadLetter = {
	topic: string
	partition: number
	offset: number
	key: string | null
	originalTopic: string
	exceptionClass: string | null
	exceptionMessage: string | null
	timestamp: string
	type: string | null
	eventId: string | null
	value: string | null
	replayedAt: string | null
}

export type ReplayResponse = { topic: string; messageKey: string; message: string }

export type FailureRate = { failureRate: number; updatedAt: string }
