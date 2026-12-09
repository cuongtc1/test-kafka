package com.eduflow.common.kafka;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/** The JSON settings every producer and consumer must share, so both sides read the same bytes the same way. */
final class EventJsonMapper {

	private EventJsonMapper() {
	}

	static JsonMapper create() {
		return JsonMapper.builder()
				// "2026-12-09T08:15:30Z" rather than a number: readable in Kafka UI
				.disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
				// An old consumer must accept a payload that gained a new optional field (AGENTS.md Rule 4)
				.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
	}
}
