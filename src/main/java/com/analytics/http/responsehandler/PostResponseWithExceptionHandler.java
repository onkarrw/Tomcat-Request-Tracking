package com.analytics.http.responsehandler;

import com.analytics.http.StaticContextHolder;
import com.analytics.http.SystemErrorCode;
import com.analytics.http.SystemException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpException;

public class PostResponseWithExceptionHandler extends DefaultResponse {

	private ObjectMapper mapper() {
		return StaticContextHolder.getBean(ObjectMapper.class);
	}

	public PostResponseWithExceptionHandler(String url) {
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
			LOGGER.debug("response status: {} message: {}", httpErrorCode, responseMessage);
			throw new SystemException(responseMessage, SystemErrorCode.HTTP_ERROR, httpErrorCode);
		}
		if (httpEntity != null) {
			String response = entityToString(httpEntity);
			LOGGER.debug("Response String :{}", response);
			return response;
		}
		return classicHttpResponse.toString();
	}
}
