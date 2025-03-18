package com.analytics.http;

import com.analytics.http.responsehandler.GetResponseHandler;
import com.analytics.http.responsehandler.PostResponseHandler;
import com.analytics.http.responsehandler.PostResponseWithExceptionHandler;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.KeyManagementException;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.SSLContext;
import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.client5.http.ssl.TrustAllStrategy;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.pool.PoolConcurrencyPolicy;
import org.apache.hc.core5.pool.PoolReusePolicy;
import org.apache.hc.core5.ssl.SSLContextBuilder;
import org.apache.hc.core5.util.TimeValue;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Shared Apache HttpClient 5 pool for outbound HTTP. TLS trusts all certificates and skips hostname
 * verification — intended for local / self-signed testing only; do not use in production without
 * replacing the TLS strategy.
 */
public class Http5Utils {

	private static final Logger LOGGER = LogManager.getLogger(Http5Utils.class);
	private static final AtomicBoolean TRUST_ALL_WARNED = new AtomicBoolean(false);

	private static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
	private static final int DEFAULT_SOCKET_TIMEOUT_MS = 20_000;
	private static final int DEFAULT_KEEP_ALIVE_MS = 180_000;
	private static final int MAX_CONNECTIONS_PER_ROUTE = 100;
	private static final int MAX_TOTAL_CONNECTIONS = 500;

	private static class ClientHolder {
		static final CloseableHttpClient CLIENT = createClient();
	}

	private Http5Utils() {}

	private static CloseableHttpClient client() {
		return ClientHolder.CLIENT;
	}

	private static CloseableHttpClient createClient() {
		if (TRUST_ALL_WARNED.compareAndSet(false, true)) {
			LOGGER.warn(
					"Http5Utils: TLS trust-all + noop hostname verification is enabled (testing / localhost self-signed). "
							+ "Replace with proper trust anchors before production.");
		}
		try {
			SSLContext sslContext =
					SSLContextBuilder.create().loadTrustMaterial(TrustAllStrategy.INSTANCE).build();

			var connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
					.setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext, NoopHostnameVerifier.INSTANCE))
					.setConnPoolPolicy(PoolReusePolicy.LIFO)
					.setPoolConcurrencyPolicy(PoolConcurrencyPolicy.STRICT)
					.setMaxConnPerRoute(MAX_CONNECTIONS_PER_ROUTE)
					.setMaxConnTotal(MAX_TOTAL_CONNECTIONS)
					.build();

			return HttpClients.custom().setConnectionManager(connectionManager).build();

		} catch (NoSuchAlgorithmException | KeyStoreException | KeyManagementException e) {
			LOGGER.error("Http5Utils init failed: {}", e.getMessage(), e);
			throw new RuntimeException("Failed to initialize HTTP client pool", e);
		}
	}

	private static RequestConfig requestConfig(int connectMs, int socketMs) {
		return RequestConfig.custom()
				.setConnectionKeepAlive(TimeValue.of(DEFAULT_KEEP_ALIVE_MS, TimeUnit.MILLISECONDS))
				.setConnectionRequestTimeout(connectMs, TimeUnit.MILLISECONDS)
				.setResponseTimeout(socketMs, TimeUnit.MILLISECONDS)
				.build();
	}

	private static void applyConfig(HttpUriRequestBase request, String url, int connectMs, int socketMs)
			throws IOException {
		try {
			request.setUri(new URI(url));
		} catch (URISyntaxException e) {
			throw new IOException("Invalid URL: " + url, e);
		}
		request.setConfig(requestConfig(connectMs, socketMs));
	}

	private static void applyDefaultConfig(HttpUriRequestBase request, String url) throws IOException {
		applyConfig(request, url, DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_SOCKET_TIMEOUT_MS);
	}

	private static void setHeaders(Map<?, ?> headers, HttpUriRequestBase request) {
		if (headers == null || headers.isEmpty()) {
			return;
		}
		headers.forEach((k, v) -> request.setHeader(k.toString(), v.toString()));
	}

	private static void copyNimbusHeaders(HTTPRequest from, HttpUriRequestBase to) {
		Map<String, List<String>> map = from.getHeaderMap();
		if (map == null) {
			return;
		}
		for (Map.Entry<String, List<String>> e : map.entrySet()) {
			if (e.getValue() == null) {
				continue;
			}
			for (String v : e.getValue()) {
				if (v != null) {
					to.addHeader(e.getKey(), v);
				}
			}
		}
	}

	private static String buildNimbusRequestUrl(HTTPRequest nimbus) throws IOException {
		URI u = nimbus.getURI();
		if (u == null) {
			try {
				u = nimbus.getURL().toURI();
			} catch (URISyntaxException e) {
				throw new IOException("Invalid token/userinfo URL", e);
			}
		}
		String q = nimbus.getQuery();
		if (q != null && !q.isEmpty()) {
			String s = u.toString();
			return s.contains("?") ? s + "&" + q : s + "?" + q;
		}
		return u.toASCIIString();
	}

	private static void setNimbusBodyIfPresent(HTTPRequest nimbus, HttpPost post) {
		String body = nimbus.getBody();
		if (body == null || body.isEmpty()) {
			return;
		}
		com.nimbusds.common.contenttype.ContentType ect = nimbus.getEntityContentType();
		if (ect != null) {
			post.setEntity(new StringEntity(body, ContentType.parse(ect.toString())));
		} else {
			post.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
		}
	}

	private static void setNimbusBodyIfPresent(HTTPRequest nimbus, HttpPut put) {
		String body = nimbus.getBody();
		if (body == null || body.isEmpty()) {
			return;
		}
		com.nimbusds.common.contenttype.ContentType ect = nimbus.getEntityContentType();
		if (ect != null) {
			put.setEntity(new StringEntity(body, ContentType.parse(ect.toString())));
		} else {
			put.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
		}
	}

	private static HTTPResponse toNimbusResponse(CloseableHttpResponse ar) throws IOException {
		int code = ar.getCode();
		HTTPResponse out = new HTTPResponse(code);
		for (Header h : ar.getHeaders()) {
			out.setHeader(h.getName(), new String[] {h.getValue()});
		}
		String body;
		try {
			body = ar.getEntity() != null ? EntityUtils.toString(ar.getEntity(), StandardCharsets.UTF_8) : "";
		} catch (ParseException e) {
			throw new IOException("Failed to read response body", e);
		}
		out.setBody(body);
		return out;
	}

	private static HTTPResponse executeToNimbus(HttpUriRequestBase req, String url) throws IOException {
		applyDefaultConfig(req, url);
		try (CloseableHttpResponse ar = client().execute(req)) {
			return toNimbusResponse(ar);
		}
	}

	/**
	 * Sends a Nimbus {@link HTTPRequest} (token, userinfo, etc.) through this client so TLS matches
	 * {@link #sendGetRequest} / {@link #sendPostRequest} — required for HTTPS localhost with self-signed certs.
	 */
	public static HTTPResponse sendNimbus(HTTPRequest nimbus) throws IOException {
		String url = buildNimbusRequestUrl(nimbus);
		return switch (nimbus.getMethod()) {
			case GET -> {
				HttpGet get = new HttpGet(url);
				copyNimbusHeaders(nimbus, get);
				yield executeToNimbus(get, url);
			}
			case POST -> {
				HttpPost post = new HttpPost(url);
				copyNimbusHeaders(nimbus, post);
				setNimbusBodyIfPresent(nimbus, post);
				yield executeToNimbus(post, url);
			}
			case PUT -> {
				HttpPut put = new HttpPut(url);
				copyNimbusHeaders(nimbus, put);
				setNimbusBodyIfPresent(nimbus, put);
				yield executeToNimbus(put, url);
			}
			case DELETE -> {
				HttpDelete del = new HttpDelete(url);
				copyNimbusHeaders(nimbus, del);
				yield executeToNimbus(del, url);
			}
		};
	}

	private static void setStringEntity(HttpUriRequestBase request, String data, ContentType contentType) {
		request.setEntity(contentType == null ? new StringEntity(data) : new StringEntity(data, contentType));
	}

	private static void setFormEntity(HttpUriRequestBase request, ArrayList<NameValuePair> data) {
		request.setEntity(new UrlEncodedFormEntity(data, StandardCharsets.UTF_8));
	}

	private static String executeForBodyString(
			HttpUriRequestBase request,
			String url,
			HttpClientResponseHandler<String> handler,
			int connectMs,
			int socketMs) {
		try {
			applyConfig(request, url, connectMs, socketMs);
			return client().execute(request, handler);
		} catch (SystemException e) {
			LOGGER.error("Request to {} failed: {}", url, e.getMessage(), e);
			throw e;
		} catch (Exception e) {
			LOGGER.error("Request to {} failed: {}", url, e.getMessage(), e);
			throw new SystemException("Error executing HTTP request", SystemErrorCode.HTTP_ERROR, null);
		}
	}

	private static String executeForBodyString(
			HttpUriRequestBase request, String url, HttpClientResponseHandler<String> handler) {
		return executeForBodyString(request, url, handler, DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_SOCKET_TIMEOUT_MS);
	}

	public static String sendGetRequest(String url) {
		return sendGetRequest(url, new HashMap<>());
	}

	public static String sendGetRequest(String url, HashMap<String, String> headers) {
		HttpGet get = new HttpGet(url);
		setHeaders(headers, get);
		LOGGER.debug("GET {}", url);
		return executeForBodyString(get, url, new GetResponseHandler(url));
	}

	public static String sendPostRequestWithTimeout(
			String url, String data, ContentType contentType, Map<?, ?> headers, int connectMs, int socketMs) {
		HttpPost post = new HttpPost(url);
		setStringEntity(post, data, contentType);
		setHeaders(headers, post);
		LOGGER.debug("POST {}", url);
		return executeForBodyString(post, url, new PostResponseHandler(url), connectMs, socketMs);
	}

	public static String sendPostRequest(String url, String data, ContentType contentType, HashMap<String, String> headers) {
		return sendPostRequest(url, data, contentType, headers, Boolean.FALSE);
	}

	public static String sendPostRequest(
			String url,
			String data,
			ContentType contentType,
			HashMap<String, String> headers,
			Boolean throwExceptionIfOutOfBoundsResponse) {
		HttpPost post = new HttpPost(url);
		setHeaders(headers, post);
		setStringEntity(post, data, contentType);
		LOGGER.debug("POST {}", url);
		HttpClientResponseHandler<String> handler =
				Boolean.TRUE.equals(throwExceptionIfOutOfBoundsResponse)
						? new PostResponseWithExceptionHandler(url)
						: new PostResponseHandler(url);
		return executeForBodyString(post, url, handler);
	}

	public static String sendPostRequest(
			String url,
			ArrayList<NameValuePair> postParameters,
			ContentType contentType,
			HashMap<String, String> header) {
		return sendPostRequest(url, postParameters, contentType, header, Boolean.FALSE);
	}

	public static String sendPostRequest(
			String url,
			ArrayList<NameValuePair> postParameters,
			ContentType contentType,
			HashMap<String, String> header,
			Boolean throwExceptionIfOutOfBoundsResponse) {
		HttpPost post = new HttpPost(url);
		setHeaders(header, post);
		setFormEntity(post, postParameters);
		if (contentType != null) {
			post.setHeader("Content-Type", contentType.toString());
		}
		LOGGER.debug("POST (form) {}", url);
		HttpClientResponseHandler<String> handler =
				Boolean.TRUE.equals(throwExceptionIfOutOfBoundsResponse)
						? new PostResponseWithExceptionHandler(url)
						: new PostResponseHandler(url);
		return executeForBodyString(post, url, handler);
	}
}
