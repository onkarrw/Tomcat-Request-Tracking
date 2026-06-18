package com.analytics.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ensures schema DDL runs before Hibernate starts, so {@code CREATE IF NOT EXISTS}
 * can create missing tables and JPA then validates/updates against them.
 */
@Configuration
public class SchemaBootstrapConfiguration {

	@Bean
	static BeanFactoryPostProcessor entityManagerFactoryDependsOnSchema() {
		return beanFactory -> {
			if (beanFactory.containsBeanDefinition("entityManagerFactory")
					&& beanFactory.containsBeanDefinition("postgresqlSchemaEnsurer")) {
				beanFactory.getBeanDefinition("entityManagerFactory").setDependsOn("postgresqlSchemaEnsurer");
			}
		};
	}
}
