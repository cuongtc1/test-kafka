package com.eduflow.course.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CourseRepository extends JpaRepository<Course, UUID>, JpaSpecificationExecutor<Course> {

	/**
	 * A page of courses <em>with their topic</em>. Without the entity graph, the topic is a LAZY proxy and reading
	 * {@code topic.getName()} for each row sends one more SELECT per distinct topic: the N+1 problem. The entity graph
	 * makes Hibernate add {@code left join topic} to the same SELECT (a fetch join). The COUNT query for the page total
	 * is left without the join.
	 */
	@Override
	@EntityGraph(attributePaths = "topic")
	Page<Course> findAll(Specification<Course> spec, Pageable pageable);

	/** Several courses with their topic, in one SELECT, whatever their status. Unknown ids are simply missing. */
	@EntityGraph(attributePaths = "topic")
	List<Course> findWithTopicByIdIn(Collection<UUID> ids);

	/** One course with its topic, in one SELECT, only when it has the given status. */
	@Query("select c from Course c join fetch c.topic where c.id = :id and c.status = :status")
	Optional<Course> findWithTopic(UUID id, CourseStatus status);
}
