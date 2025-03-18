package com.analytics.http.responsehandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class DefaultResponse implements HttpClientResponseHandler<String> {

	protected static final Logger LOGGER = LoggerFactory.getLogger(DefaultResponse.class);

	protected final String url;

	protected DefaultResponse(String url) {
		this.url = url;
	}

	protected static String entityToString(HttpEntity httpEntity) throws IOException {
		if (httpEntity == null) {
			return "";
		}
		try {
			return EntityUtils.toString(httpEntity, StandardCharsets.UTF_8);
		} catch (ParseException e) {
			throw new IOException("Failed to read HTTP entity", e);
		}
	}

	@Override
	public abstract String handleResponse(ClassicHttpResponse classicHttpResponse) throws HttpException, IOException;
}
