package com.analytics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TomcatAccessEventRequest(
		@NotBlank @Size(max = 16) String method,
		@NotBlank @Size(max = 2048) String requestUri,
		@Size(max = 8192) String queryString,
		@PositiveOrZero int status,
		@PositiveOrZero long durationMs,
		@Size(max = 255) String contextPath,
		@Size(max = 64) String remoteAddr,
		/** When sent by the Tomcat valve: request completion time (ISO-8601). If null, server uses receive time. */
		Instant occurredAt) {
}
