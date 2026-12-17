package com.eduflow.notification.directory;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.CoursePublished;
import com.eduflow.contracts.event.CourseUpdated;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumes {@code eduflow.course.events} in the {@code notification-service} group to keep course titles. */
@Component
public class CourseEventsListener {

	private final DirectoryService directory;

	public CourseEventsListener(DirectoryService directory) {
		this.directory = directory;
	}

	/** The topic also carries SeatReserved and SeatRejected: ignored here. */
	@KafkaListener(topics = EventTopics.COURSE_EVENTS)
	public void on(EventEnvelope<?> event) {
		switch (event.payload()) {
			case CoursePublished course -> directory.saveCourse(event.eventId(), course.courseId(), course.title());
			case CourseUpdated course -> directory.saveCourse(event.eventId(), course.courseId(), course.title());
			default -> {
				// not about the course itself
			}
		}
	}
}
