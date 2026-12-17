package com.eduflow.notification.monitor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.admin.GroupListing;
import org.apache.kafka.clients.admin.ListConsumerGroupOffsetsSpec;
import org.apache.kafka.clients.admin.ListGroupsOptions;
import org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.TopicPartition;
import org.springframework.stereotype.Service;

/**
 * 🧠 Consumer lag: how far each consumer group is behind on each partition.
 *
 * <p>
 * A partition is a log; every record has an offset (0, 1, 2...). The <em>end offset</em> is where the next record will
 * be written; the <em>committed offset</em> of a group is the next record it will read. Their difference is the lag:
 * records written but not processed yet by that group. A lag that stays near 0 is a healthy consumer; a lag that grows
 * means the consumer is slower than the producers, or stopped (group state {@code EMPTY}: no member left).
 *
 * <p>
 * Kafka does not store the lag: it is computed here from two admin calls (committed offsets per group, end offsets per
 * partition). The monitor's own groups are left out: one per running instance, they are not part of the system.
 */
@Service
public class ConsumerLagService {

	private static final long TIMEOUT_SECONDS = 5;

	private final Admin admin;

	public ConsumerLagService(Admin admin) {
		this.admin = admin;
	}

	public List<GroupLag> lag() {
		List<String> groupIds = get(admin.listGroups(ListGroupsOptions.forConsumerGroups()).all()).stream()
				.map(GroupListing::groupId)
				.filter(id -> !id.startsWith(MonitorListener.GROUP_PREFIX))
				.sorted()
				.toList();
		if (groupIds.isEmpty()) {
			return List.of();
		}
		Map<String, ConsumerGroupDescription> descriptions = get(admin.describeConsumerGroups(groupIds).all());
		Map<String, Map<TopicPartition, OffsetAndMetadata>> committed = get(admin
				.listConsumerGroupOffsets(groupIds.stream()
						.collect(Collectors.toMap(Function.identity(), id -> new ListConsumerGroupOffsetsSpec())))
				.all());
		Map<TopicPartition, Long> ends = endOffsets(committed);

		List<GroupLag> groups = new ArrayList<>();
		for (String groupId : groupIds) {
			ConsumerGroupDescription description = descriptions.get(groupId);
			Map<String, List<PartitionLag>> byTopic = new TreeMap<>();
			committed.getOrDefault(groupId, Map.of()).forEach((partition, offset) -> {
				if (offset != null && ends.containsKey(partition)) {
					long end = ends.get(partition);
					byTopic.computeIfAbsent(partition.topic(), topic -> new ArrayList<>()).add(new PartitionLag(
							partition.partition(), offset.offset(), end, Math.max(0, end - offset.offset())));
				}
			});
			List<TopicLag> topics = byTopic.entrySet().stream().map(entry -> {
				List<PartitionLag> partitions = entry.getValue().stream()
						.sorted(Comparator.comparingInt(PartitionLag::partition)).toList();
				return new TopicLag(entry.getKey(), partitions.stream().mapToLong(PartitionLag::lag).sum(), partitions);
			}).toList();
			groups.add(new GroupLag(groupId, description.groupState().name(), description.members().size(),
					topics.stream().mapToLong(TopicLag::lag).sum(), topics));
		}
		return groups;
	}

	/** The end offset of every watched partition some group has committed on. */
	private Map<TopicPartition, Long> endOffsets(Map<String, Map<TopicPartition, OffsetAndMetadata>> committed) {
		Set<String> watched = Set.copyOf(MonitorTopics.all());
		Map<TopicPartition, OffsetSpec> request = committed.values().stream()
				.flatMap(offsets -> offsets.keySet().stream())
				.filter(partition -> watched.contains(partition.topic()))
				.distinct()
				.collect(Collectors.toMap(Function.identity(), partition -> OffsetSpec.latest()));
		if (request.isEmpty()) {
			return Map.of();
		}
		Map<TopicPartition, ListOffsetsResultInfo> ends = get(admin.listOffsets(request).all());
		return ends.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().offset()));
	}

	private static <T> T get(KafkaFuture<T> future) {
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while asking Kafka for consumer offsets", ex);
		}
		catch (ExecutionException | TimeoutException ex) {
			throw new IllegalStateException("Kafka did not answer the consumer lag query", ex);
		}
	}

	/**
	 * @param state Kafka's group state: {@code STABLE} (members reading), {@code EMPTY} (no member: the service is
	 *        stopped), {@code PREPARING_REBALANCE}...
	 */
	public record GroupLag(String groupId, String state, int members, long lag, List<TopicLag> topics) {
	}

	public record TopicLag(String topic, long lag, List<PartitionLag> partitions) {
	}

	/**
	 * @param committed the next offset the group will read
	 * @param end the offset the next record will get
	 */
	public record PartitionLag(int partition, long committed, long end, long lag) {
	}
}
