package com.analytics.repository;

import com.analytics.dto.HttpPathHitCountRow;
import com.analytics.model.Event;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

	long countByEventType(String eventType);

	long countByEventTypeAndTimestampAfter(String eventType, Instant after);

	List<Event> findByEventTypeOrderByTimestampDesc(String eventType, Pageable pageable);

	List<Event> findAllByOrderByTimestampDesc(Pageable pageable);

	@Query(
			"select e.httpRequestUri as requestUri, count(e) as hits from Event e where e.eventType = :eventType "
					+ "and e.httpRequestUri is not null group by e.httpRequestUri order by count(e) desc")
	List<HttpPathHitCountRow> topHttpPathsByEventType(@Param("eventType") String eventType, Pageable pageable);
}
