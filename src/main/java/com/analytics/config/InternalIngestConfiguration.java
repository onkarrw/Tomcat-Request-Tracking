package com.analytics.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
@ConditionalOnProperty(prefix = "analytics.internal-ingestion", name = "enabled", havingValue = "true")
public class InternalIngestConfiguration {

	@Bean
	FilterRegistrationBean<InternalIngestApiKeyFilter> internalIngestApiKeyFilterRegistration(
			AnalyticsInternalIngestProperties properties) {
		var bean = new FilterRegistrationBean<>(new InternalIngestApiKeyFilter(properties));
		bean.setOrder(Ordered.HIGHEST_PRECEDENCE);
		bean.addUrlPatterns(properties.getPath());
		return bean;
	}
}
