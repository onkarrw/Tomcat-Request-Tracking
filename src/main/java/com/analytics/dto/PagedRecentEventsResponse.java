package com.analytics.dto;

import com.analytics.model.Event;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;

/** Paginated {@code GET /events/recent} payload. */
public record PagedRecentEventsResponse(
		List<EventRecordResponse> content,
		long totalElements,
		int totalPages,
		int page,
		int size,
		boolean first,
		boolean last,
		/** Time filter actually applied ({@code null} when {@code allTime}). */
		Instant effectiveFrom,
		Instant effectiveTo,
		boolean allTime) {

	public static PagedRecentEventsResponse from(
			Page<Event> page, Instant effectiveFrom, Instant effectiveTo, boolean allTime) {
		return new PagedRecentEventsResponse(
				page.getContent().stream().map(EventRecordResponse::from).toList(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.getNumber(),
				page.getSize(),
				page.isFirst(),
				page.isLast(),
				effectiveFrom,
				effectiveTo,
				allTime);
	}
}
