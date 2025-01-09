package com.analytics.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(RabbitTemplate.class)
public class RabbitMQConfig {

	@Bean
	public Queue analyticsEventsQueue(@Value("${analytics.rabbitmq.events-queue}") String queueName) {
		return new Queue(queueName, true);
	}

	@Bean
	public DirectExchange analyticsEventsExchange(@Value("${analytics.rabbitmq.events-exchange}") String exchange) {
		return new DirectExchange(exchange, true, false);
	}

	@Bean
	public Binding analyticsEventsBinding(
			Queue analyticsEventsQueue,
			DirectExchange analyticsEventsExchange,
			@Value("${analytics.rabbitmq.events-routing-key}") String routingKey) {
		return BindingBuilder.bind(analyticsEventsQueue).to(analyticsEventsExchange).with(routingKey);
	}

	@Bean
	public Jackson2JsonMessageConverter analyticsJacksonMessageConverter(ObjectMapper objectMapper) {
		Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
		DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
		typeMapper.setTrustedPackages("com.analytics.dto", "java.util", "java.time");
		converter.setJavaTypeMapper(typeMapper);
		return converter;
	}

	/**
	 * Spring Boot 4 no longer exposes {@code RabbitTemplateCustomizer}; apply JSON conversion on the auto-configured
	 * {@link RabbitTemplate} after creation.
	 */
	@Bean
	public InitializingBean analyticsRabbitTemplateJackson(
			RabbitTemplate rabbitTemplate, Jackson2JsonMessageConverter analyticsJacksonMessageConverter) {
		return () -> rabbitTemplate.setMessageConverter(analyticsJacksonMessageConverter);
	}
}
