package com.analytics.dto;

public record HealthResponse(String status, String application, DatabaseStatus database) {

	public record DatabaseStatus(String status) {
	}
}
