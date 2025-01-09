package com.analytics.dto;

import com.analytics.model.Event;
import java.time.Instant;
import java.util.UUID;

public record EventResponse(UUID id, String eventType, String userId, Instant timestamp) {

	public static EventResponse from(Event event) {
		return new EventResponse(
				event.getId(), event.getEventType(), event.getUserId(), event.getTimestamp());
	}
}
