package com.analytics;

import com.analytics.config.AnalyticsInternalIngestProperties;
import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.config.PostgreSqlDatabaseEnsurer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.redis.repository.configuration.EnableRedisRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableJpaRepositories(basePackages = "com.analytics.repository")
@EnableRedisRepositories(basePackages = "com.analytics.redis")
@EnableConfigurationProperties({AnalyticsOAuth2Properties.class, AnalyticsInternalIngestProperties.class})
public class AnalyticsApplication {

	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(AnalyticsApplication.class);
		application.addListeners(new PostgreSqlDatabaseEnsurer());
		application.run(args);
	}
}
