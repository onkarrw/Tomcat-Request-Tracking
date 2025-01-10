package com.analytics.dto;

/** Spring Data JPA projection for grouped HTTP path counts. */
public interface HttpPathHitCountRow {
	String getRequestUri();

	Long getHits();
}
