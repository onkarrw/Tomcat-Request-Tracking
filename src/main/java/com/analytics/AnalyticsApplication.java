package com.analytics;

import com.analytics.config.AnalyticsInternalIngestProperties;
import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.config.PostgreSqlDatabaseEnsurer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.repository.configuration.EnableRedisRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableJpaRepositories(basePackages = "com.analytics.repository")
@EnableRedisRepositories(basePackages = "com.analytics.redis")
@EnableConfigurationProperties({AnalyticsOAuth2Properties.class, AnalyticsInternalIngestProperties.class})
public class AnalyticsApplication {

	private static final Logger log = LoggerFactory.getLogger(AnalyticsApplication.class);

	@Bean
	ApplicationListener<ApplicationReadyEvent> logRedisOnReady(ObjectProvider<RedisConnectionFactory> redis) {
		return event -> {
			RedisConnectionFactory factory = redis.getIfAvailable();
			if (factory == null) {
				return;
			}
			String target =
					factory instanceof LettuceConnectionFactory lettuce
							? lettuce.getHostName() + ":" + lettuce.getPort() + "/" + lettuce.getDatabase()
							: factory.getClass().getSimpleName();
			try (RedisConnection connection = factory.getConnection()) {
				log.info("Redis: connected to {} (PING -> {})", target, connection.ping());
			} catch (Exception e) {
				log.warn("Redis: not connected to {} — {}", target, e.getMessage());
			}
		};
	}

	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(AnalyticsApplication.class);
		application.addListeners(new PostgreSqlDatabaseEnsurer());
		application.run(args);
	}
}
