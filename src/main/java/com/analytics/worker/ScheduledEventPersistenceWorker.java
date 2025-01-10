package com.analytics.worker;

import com.analytics.dto.EventIngestMessage;
import com.analytics.queue.EventQueue;
import com.analytics.service.EventPersistenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScheduledEventPersistenceWorker {

	private static final Logger log = LoggerFactory.getLogger(ScheduledEventPersistenceWorker.class);

	private final EventQueue eventQueue;
	private final EventPersistenceService eventPersistenceService;
	private final StringRedisTemplate redisTemplate;

	@Value("${analytics.events.drain-max-messages-per-tick:500}")
	private int maxMessagesPerTick;

	@Value("${analytics.events.drain-poll-timeout-ms:100}")
	private long pollTimeoutMs;

	public ScheduledEventPersistenceWorker(
			EventQueue eventQueue,
			EventPersistenceService eventPersistenceService,
			StringRedisTemplate redisTemplate) {
		this.eventQueue = eventQueue;
		this.eventPersistenceService = eventPersistenceService;
		this.redisTemplate = redisTemplate;
	}

	@Scheduled(fixedDelayString = "${analytics.events.drain-fixed-delay-ms:1000}")
	public void scheduledDrain() {
		processPendingBatch();
	}

	/** Drains up to {@code maxMessagesPerTick} messages; safe to call from tests for a synchronous flush. */
	public void processPendingBatch() {
		for (int i = 0; i < maxMessagesPerTick; i++) {
			EventIngestMessage message = eventQueue.poll(pollTimeoutMs);
			if (message == null) {
				break;
			}
			try {
				eventPersistenceService.persistFromMessage(message);
				evictStatsCache(message.eventType());
			} catch (Exception ex) {
				log.error("Failed to persist event from queue: {}", message, ex);
			}
		}
	}

	private void evictStatsCache(String eventType) {
		try {
			redisTemplate.delete("event_count:" + eventType);
		} catch (Exception ex) {
			log.warn("Failed to evict stats cache for {}: {}", eventType, ex.getMessage());
		}
	}
}
