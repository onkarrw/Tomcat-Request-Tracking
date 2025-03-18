package com.analytics.http.responsehandler;

import com.analytics.http.StaticContextHolder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpException;

/** Same response handling rules as {@link PostResponseHandler}, for GET calls. */
public class GetResponseHandler extends DefaultResponse {

	private ObjectMapper mapper() {
		return StaticContextHolder.getBean(ObjectMapper.class);
	}

	public GetResponseHandler(String url) {
		super(url);
	}

	@Override
	public String handleResponse(ClassicHttpResponse classicHttpResponse) throws HttpException, IOException {
		int httpErrorCode = classicHttpResponse.getCode();
		HttpEntity httpEntity = classicHttpResponse.getEntity();
		if (httpErrorCode < 200 || httpErrorCode > 300) {
			String responseMessage = entityToString(httpEntity);
			try {
				JsonNode jsonNode = mapper().readTree(responseMessage);
				responseMessage = jsonNode.toString();
			} catch (Exception ignored) {
				LOGGER.error("Failed to parse JSON response");
			}
			LOGGER.debug("Response status code out of range 200-300");
			LOGGER.debug("response status: {} message: {}", httpErrorCode, responseMessage);
			return responseMessage;
		} else if (httpEntity != null) {
			String response = entityToString(httpEntity);
			LOGGER.debug("Response String :{}", response);
			return response;
		}

		return classicHttpResponse.toString();
	}
}
