package com.analytics.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
/** AMQP topology and Jackson 3 JSON message conversion. */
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
	public JacksonJsonMessageConverter analyticsJacksonMessageConverter() {
		return new JacksonJsonMessageConverter("com.analytics.dto", "java.util", "java.time");
	}

	@Bean
	public InitializingBean analyticsRabbitTemplateJackson(
			RabbitTemplate rabbitTemplate, JacksonJsonMessageConverter analyticsJacksonMessageConverter) {
		return () -> rabbitTemplate.setMessageConverter(analyticsJacksonMessageConverter);
	}
}
