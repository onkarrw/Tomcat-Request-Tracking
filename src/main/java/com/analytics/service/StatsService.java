package com.analytics.service;

import com.analytics.dto.EventCountResponse;
import com.analytics.repository.EventRepository;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

	private final StringRedisTemplate redisTemplate;
	private final EventRepository eventRepository;
	private final Duration eventCountTtl;

	public StatsService(
			StringRedisTemplate redisTemplate,
			EventRepository eventRepository,
			@Value("${analytics.cache.event-count-ttl:60s}") Duration eventCountTtl) {
		this.redisTemplate = redisTemplate;
		this.eventRepository = eventRepository;
		this.eventCountTtl = eventCountTtl;
	}

	@Transactional(readOnly = true)
	public EventCountResponse getEventCount(String eventType) {
		String key = "event_count:" + eventType;
		String cached = redisTemplate.opsForValue().get(key);
		if (cached != null) {
			return new EventCountResponse(eventType, Long.parseLong(cached));
		}
		long count = eventRepository.countByEventType(eventType);
		redisTemplate.opsForValue().set(key, Long.toString(count), eventCountTtl);
		return new EventCountResponse(eventType, count);
	}
}
