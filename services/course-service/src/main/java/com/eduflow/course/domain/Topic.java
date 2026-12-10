package com.eduflow.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** A subject that groups courses in the catalog, e.g. "Programming". */
@Entity
@Table(name = "topic")
public class Topic {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(nullable = false, length = 60)
	private String name;

	/** For Hibernate only. */
	protected Topic() {
	}

	public Topic(String name) {
		this.name = name.trim();
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}
}
