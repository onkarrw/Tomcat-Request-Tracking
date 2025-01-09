package com.analytics.queue;

import com.analytics.dto.EventIngestMessage;

public interface EventQueue {

	void enqueue(EventIngestMessage message);

	/**
	 * @param timeoutMs maximum time to wait for the next message
	 * @return the next message, or {@code null} if none became available in time
	 */
	EventIngestMessage poll(long timeoutMs);
}
