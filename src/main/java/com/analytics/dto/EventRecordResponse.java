package com.analytics.dto;

import com.analytics.model.Event;
import java.time.Instant;
import java.util.UUID;

/** One row from {@code events} for API / UI. */
public record EventRecordResponse(
		UUID id,
		String eventType,
		String userId,
		Instant timestamp,
		String httpMethod,
		String httpRequestUri,
		String httpQueryString,
		Integer httpStatus,
		Long httpDurationMs,
		String httpContextPath,
		String httpRemoteAddr) {

	public static EventRecordResponse from(Event e) {
		return new EventRecordResponse(
				e.getId(),
				e.getEventType(),
				e.getUserId(),
				e.getTimestamp(),
				e.getHttpMethod(),
				e.getHttpRequestUri(),
				e.getHttpQueryString(),
				e.getHttpStatus(),
				e.getHttpDurationMs(),
				e.getHttpContextPath(),
				e.getHttpRemoteAddr());
	}
}
