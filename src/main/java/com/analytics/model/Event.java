package com.analytics.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "events",
		indexes = {
			@Index(name = "idx_events_event_type", columnList = "event_type"),
			@Index(name = "idx_events_timestamp", columnList = "event_timestamp"),
			@Index(name = "idx_events_http_status", columnList = "http_status")
		})
@Getter
@Setter
@NoArgsConstructor
public class Event {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@JdbcTypeCode(SqlTypes.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "event_type", nullable = false, length = 128)
	private String eventType;

	@Column(name = "user_id", nullable = false, length = 255)
	private String userId;

	@Column(name = "event_timestamp", nullable = false)
	private Instant timestamp;

	/** Set for {@code TOMCAT_HTTP} rows (Catalina Valve / internal ingest). */
	@Column(name = "http_method", length = 16)
	private String httpMethod;

	@Column(name = "http_request_uri", length = 2048)
	private String httpRequestUri;

	@Lob
	@Column(name = "http_query_string")
	private String httpQueryString;

	@Column(name = "http_status")
	private Integer httpStatus;

	@Column(name = "http_duration_ms")
	private Long httpDurationMs;

	@Column(name = "http_context_path", length = 255)
	private String httpContextPath;

	@Column(name = "http_remote_addr", length = 64)
	private String httpRemoteAddr;
}
