package com.analytics.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Setter
@ConfigurationProperties(prefix = "analytics.internal-ingestion")
public class AnalyticsInternalIngestProperties {

	private static final String DEFAULT_PATH = "/internal/ingest";

	@Getter
    private boolean enabled = false;
	/** Shared secret for header X-Analytics-Internal-Key. If blank, the ingest endpoint does not require the header (dev only). */
	@Getter
    private String apiKey = "";
	/** POST path on this Spring Boot app (not your Tomcat webapp path). Blank uses /internal/ingest. */
	private String path = DEFAULT_PATH;

    public String getPath() {
		if (path == null || path.isBlank()) {
			return DEFAULT_PATH;
		}
		String p = path.trim();
		if (!p.startsWith("/")) {
			p = "/" + p;
		}
		return p;
	}

}
