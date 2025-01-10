package com.analytics.queue;

import com.analytics.dto.EventIngestMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnBean(RabbitTemplate.class)
public class RabbitEventQueue implements EventQueue {

	private final RabbitTemplate rabbitTemplate;

	@Value("${analytics.rabbitmq.events-exchange}")
	private String eventsExchange;

	@Value("${analytics.rabbitmq.events-routing-key}")
	private String eventsRoutingKey;

	@Value("${analytics.rabbitmq.events-queue}")
	private String eventsQueue;

	@Override
	public void enqueue(EventIngestMessage message) {
		rabbitTemplate.convertAndSend(eventsExchange, eventsRoutingKey, message);
	}

	@Override
	public EventIngestMessage poll(long timeoutMs) {
		Object payload = rabbitTemplate.receiveAndConvert(eventsQueue, timeoutMs);
		if (payload instanceof EventIngestMessage e) {
			return e;
		}
		return null;
	}
}
