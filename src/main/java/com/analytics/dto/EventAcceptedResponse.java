package com.analytics.dto;

import java.util.UUID;

/** Returned when an event is accepted onto the queue (not yet persisted). */
public record EventAcceptedResponse(String status, UUID correlationId) {
}
