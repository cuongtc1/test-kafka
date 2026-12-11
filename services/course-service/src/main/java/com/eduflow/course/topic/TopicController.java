package com.eduflow.course.topic;

import com.eduflow.course.domain.TopicRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The topics, for the admin course dialog (SCR08) and the catalog filter (SCR03). Any logged-in user. */
@RestController
public class TopicController {

	private final TopicRepository topics;

	public TopicController(TopicRepository topics) {
		this.topics = topics;
	}

	@GetMapping("/api/topics")
	public List<TopicResponse> list() {
		return topics.findAll(Sort.by("name")).stream()
				.map(topic -> new TopicResponse(topic.getId(), topic.getName()))
				.toList();
	}

	public record TopicResponse(UUID id, String name) {
	}
}
