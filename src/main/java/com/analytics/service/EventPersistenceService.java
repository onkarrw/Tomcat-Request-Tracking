package com.analytics.service;

import com.analytics.dto.EventIngestMessage;
import com.analytics.model.Event;
import com.analytics.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EventPersistenceService {

	private final EventRepository eventRepository;

	@Transactional
	public Event persistFromMessage(EventIngestMessage message) {
		Event event = new Event();
		event.setEventType(message.eventType());
		event.setUserId(message.userId());
		event.setTimestamp(message.timestamp());
		event.setHttpMethod(message.httpMethod());
		event.setHttpRequestUri(message.httpRequestUri());
		event.setHttpQueryString(message.httpQueryString());
		event.setHttpStatus(message.httpStatus());
		event.setHttpDurationMs(message.httpDurationMs());
		event.setHttpContextPath(message.httpContextPath());
		event.setHttpRemoteAddr(message.httpRemoteAddr());
		return eventRepository.save(event);
	}
}
