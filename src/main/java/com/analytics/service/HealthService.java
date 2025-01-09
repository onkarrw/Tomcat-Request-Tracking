package com.analytics.service;

import com.analytics.dto.HealthResponse;
import com.analytics.repository.SiteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HealthService {

	private final SiteRepository siteRepository;

	public HealthResponse getHealth() {
		String dbStatus = "UNKNOWN";
		try {
			siteRepository.count();
			dbStatus = "UP";
		} catch (Exception e) {
			dbStatus = "DOWN";
		}
		return new HealthResponse(
				"UP",
				"mini-analytics",
				new HealthResponse.DatabaseStatus(dbStatus));
	}
}
