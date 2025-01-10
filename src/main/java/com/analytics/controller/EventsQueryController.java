package com.analytics.controller;

import com.analytics.dto.HttpPathHitCountRow;
import com.analytics.dto.PagedRecentEventsResponse;
import com.analytics.repository.EventRepository;
import com.analytics.repository.EventSearchSpecifications;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Validated
@RequiredArgsConstructor
public class EventsQueryController {

	private static final int DEFAULT_WINDOW_HOURS = 2;

	private final EventRepository eventRepository;

	@GetMapping("/events/recent")
	public PagedRecentEventsResponse recent(
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "100") @Min(1) @Max(500) int limit,
			@RequestParam(required = false) String eventType,
			@RequestParam(required = false) Instant from,
			@RequestParam(required = false) Instant to,
			@RequestParam(defaultValue = "false") boolean allTime,
			@RequestParam(required = false) Integer httpStatus,
			@RequestParam(required = false, defaultValue = "eq") String statusOp,
			@RequestParam(required = false) Long minDurationMs,
			@RequestParam(required = false) String search) {

		if (httpStatus != null
				&& !"eq".equalsIgnoreCase(statusOp)
				&& !"ne".equalsIgnoreCase(statusOp)) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "statusOp must be eq or ne when httpStatus is set");
		}

		Instant effectiveFrom;
		Instant effectiveTo;
		if (allTime) {
			effectiveFrom = null;
			effectiveTo = null;
		} else if (from == null && to == null) {
			effectiveTo = Instant.now();
			effectiveFrom = effectiveTo.minus(DEFAULT_WINDOW_HOURS, ChronoUnit.HOURS);
		} else {
			effectiveFrom = from;
			effectiveTo = to;
			if (effectiveFrom != null && effectiveTo != null && effectiveFrom.isAfter(effectiveTo)) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be before or equal to to");
			}
		}

		var pageable = PageRequest.of(page, limit, Sort.by(Sort.Direction.DESC, "timestamp"));
		var spec = EventSearchSpecifications.recentFiltered(
				eventType, effectiveFrom, effectiveTo, httpStatus, statusOp, minDurationMs, search);
		var result = eventRepository.findAll(spec, pageable);
		return PagedRecentEventsResponse.from(result, effectiveFrom, effectiveTo, allTime);
	}

	/** Aggregated request URIs (default event type {@code TOMCAT_HTTP} for Tomcat valve traffic). */
	@GetMapping("/events/http-paths")
	public List<HttpPathHitCountRow> httpPaths(
			@RequestParam(defaultValue = "TOMCAT_HTTP") String eventType,
			@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
		return eventRepository.topHttpPathsByEventType(eventType.trim(), PageRequest.of(0, limit));
	}
}
