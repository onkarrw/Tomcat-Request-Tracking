package com.analytics.controller;

import com.analytics.dto.HealthResponse;
import com.analytics.service.HealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

	private final HealthService healthService;

	@GetMapping("/health")
	public HealthResponse health() {
		return healthService.getHealth();
	}
}
