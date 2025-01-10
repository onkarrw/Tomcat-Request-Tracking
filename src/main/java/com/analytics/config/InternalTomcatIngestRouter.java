package com.analytics.config;

import com.analytics.dto.EventAcceptedResponse;
import com.analytics.dto.EventIngestMessage;
import com.analytics.dto.TomcatAccessEventRequest;
import com.analytics.queue.EventQueue;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.web.servlet.function.RequestPredicates.POST;
import static org.springframework.web.servlet.function.RouterFunctions.route;

@Configuration
@ConditionalOnProperty(prefix = "analytics.internal-ingestion", name = "enabled", havingValue = "true")
public class InternalTomcatIngestRouter {

	@Bean
	public RouterFunction<ServerResponse> internalTomcatIngest(
			EventQueue eventQueue,
			AnalyticsInternalIngestProperties props,
			Validator validator) {
		String path = props.getPath();
		return route(POST(path), request -> {
			TomcatAccessEventRequest body;
			try {
				body = request.body(TomcatAccessEventRequest.class);
			} catch (Exception e) {
				return ServerResponse.badRequest()
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"error\":\"invalid json\"}");
			}
			var violations = validator.validate(body);
			if (!violations.isEmpty()) {
				return ServerResponse.badRequest()
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"error\":\"validation failed\"}");
			}
			Instant ts = body.occurredAt() != null ? body.occurredAt() : Instant.now();
			String userId =
					body.remoteAddr() != null && !body.remoteAddr().isBlank() ? body.remoteAddr() : "tomcat";
			var message = EventIngestMessage.tomcatAccess(
					ts,
					userId,
					body.method(),
					body.requestUri(),
					body.queryString(),
					body.status(),
					body.durationMs(),
					body.contextPath(),
					body.remoteAddr());
			eventQueue.enqueue(message);
			return ServerResponse.status(HttpStatus.ACCEPTED)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new EventAcceptedResponse("accepted", UUID.randomUUID()));
		});
	}
}
