package com.analytics.dto;

import java.time.Instant;

/**
 * Payload published to the RabbitMQ ingest queue. Browser events set only the first
 * three fields; Tomcat access rows populate the optional HTTP columns.
 */
public record EventIngestMessage(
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

	public static EventIngestMessage userEvent(String eventType, String userId, Instant timestamp) {
		return new EventIngestMessage(
				eventType, userId, timestamp, null, null, null, null, null, null, null);
	}

	public static EventIngestMessage tomcatAccess(
			Instant timestamp,
			String userId,
			String method,
			String requestUri,
			String queryString,
			int status,
			long durationMs,
			String contextPath,
			String remoteAddr) {
		return new EventIngestMessage(
				"TOMCAT_HTTP",
				userId,
				timestamp,
				method,
				requestUri,
				queryString,
				status,
				durationMs,
				contextPath,
				remoteAddr);
	}
}
