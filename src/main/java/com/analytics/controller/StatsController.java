package com.analytics.controller;

import com.analytics.dto.EventCountResponse;
import com.analytics.service.StatsService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Validated
public class StatsController {

	private final StatsService statsService;

	@GetMapping("/stats")
	public EventCountResponse stats(@RequestParam @NotBlank(message = "eventType is required") String eventType) {
		return statsService.getEventCount(eventType);
	}
}
