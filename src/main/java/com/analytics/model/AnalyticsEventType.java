package com.analytics.model;

/**
 * Canonical event kinds stored in {@code events} (e.g. Tomcat access, historical demo types).
 */
public enum AnalyticsEventType {
	PAGE_CLICK,
	DATA_COLLECTION,
	/** Server-wide HTTP access (e.g. Tomcat Valve → /internal/ingest). */
	TOMCAT_HTTP
}
