package com.analytics.tomcat;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;

/**
 * Publishes a JSON {@code EventIngestMessage} (TOMCAT_HTTP) to RabbitMQ on the same exchange/routing key
 * as mini-analytics, so the app's worker can {@code poll} the queue and persist one-by-one. Install the
 * <strong>shaded</strong> JAR from {@code mvn package} (bundles {@code amqp-client}) in {@code $CATALINA_HOME/lib/}.
 * <p>
 * At <strong>build</strong> time, {@code mvn package} copies Rabbit-related keys from the main app’s
 * {@code src/main/resources/application.properties} into {@code META-INF/analytics-valve.properties}
 * inside the JAR. At <strong>runtime</strong>, {@code ${ENV:default}} in those values is resolved like
 * Spring (via {@link #resolvePlaceholders}). {@code server.xml} attributes override any embedded value
 * when set.
 */
public class TomcatRequestTrackingValve extends ValveBase {

	private static final Logger LOG = Logger.getLogger(TomcatRequestTrackingValve.class.getName());

	/** Spring {@link org.springframework.amqp.support.converter.Jackson2JsonMessageConverter} uses this header. */
	public static final String SPRING_TYPE_ID_HEADER = "__TypeId__";

	public static final String EVENT_INGEST_MESSAGE_CLASS = "com.analytics.dto.EventIngestMessage";

	private String rabbitHost;
	/** Null until {@code server.xml} or embedded {@code META-INF/analytics-valve.properties} sets it. */
	private Integer rabbitPort;
	private String rabbitVirtualHost;
	private String rabbitUsername;
	private String rabbitPassword;
	private String rabbitExchange;
	private String rabbitRoutingKey;

	private boolean includeQueryString = false;

	private static final ExecutorService ASYNC = Executors.newFixedThreadPool(4, r -> {
		Thread t = new Thread(r, "analytics-tomcat-rabbit");
		t.setDaemon(true);
		return t;
	});

	private final Object rabbitLock = new Object();
	private volatile Connection rabbitConnection;

	private final AtomicLong publishFailures = new AtomicLong();
	private volatile boolean loggedConfigOnce;
	/** Whether {@code META-INF/analytics-valve.properties} was found (from application.properties at build). */
	private volatile boolean embeddedPropertiesOnClasspath;
	/** False when the JAR on Tomcat’s classpath does not include {@code com.rabbitmq:amqp-client} (wrong artifact). */
	private volatile boolean rabbitMqClientOnClasspath;

	public boolean isEnabled() {
		return true;
	}

	/** No-op; Tomcat may call from {@code server.xml}. The valve is always enabled. */
	public void setEnabled(boolean ignored) {}

	/** No-op; the valve is always enabled. */
	public void setEnabled(String ignored) {}

	public String getRabbitHost() {
		return rabbitHost;
	}

	public void setRabbitHost(String rabbitHost) {
		this.rabbitHost = rabbitHost;
	}

	public int getRabbitPort() {
		return rabbitPort != null ? rabbitPort : 5672;
	}

	public void setRabbitPort(int rabbitPort) {
		this.rabbitPort = rabbitPort;
	}

	/** Tomcat passes XML attributes as strings; without this, port may never apply. */
	public void setRabbitPort(String rabbitPort) {
		if (rabbitPort != null && !rabbitPort.isBlank()) {
			this.rabbitPort = Integer.parseInt(rabbitPort.trim());
		}
	}

	public String getRabbitVirtualHost() {
		return rabbitVirtualHost;
	}

	public void setRabbitVirtualHost(String rabbitVirtualHost) {
		this.rabbitVirtualHost = rabbitVirtualHost;
	}

	public String getRabbitUsername() {
		return rabbitUsername;
	}

	public void setRabbitUsername(String rabbitUsername) {
		this.rabbitUsername = rabbitUsername;
	}

	public String getRabbitPassword() {
		return rabbitPassword;
	}

	public void setRabbitPassword(String rabbitPassword) {
		this.rabbitPassword = rabbitPassword;
	}

	public String getRabbitExchange() {
		return rabbitExchange;
	}

	public void setRabbitExchange(String rabbitExchange) {
		this.rabbitExchange = rabbitExchange;
	}

	public String getRabbitRoutingKey() {
		return rabbitRoutingKey;
	}

	public void setRabbitRoutingKey(String rabbitRoutingKey) {
		this.rabbitRoutingKey = rabbitRoutingKey;
	}

	public boolean isIncludeQueryString() {
		return includeQueryString;
	}

	public void setIncludeQueryString(boolean includeQueryString) {
		this.includeQueryString = includeQueryString;
	}

	public void setIncludeQueryString(String includeQueryString) {
		this.includeQueryString = Boolean.parseBoolean(includeQueryString);
	}

	@Override
	protected void startInternal() throws LifecycleException {
		loadEmbeddedDefaults();
		verifyRabbitMqClientOnClasspath();
		super.startInternal();
		loggedConfigOnce = false;
		logConfigurationOnce();
	}

	private void verifyRabbitMqClientOnClasspath() {
		try {
			/* Same types {@link #publish} touches first; a thin JAR can fail here before ConnectionFactory is used. */
			Class.forName("com.rabbitmq.client.AMQP$BasicProperties$Builder");
			Class.forName("com.rabbitmq.client.ConnectionFactory");
			rabbitMqClientOnClasspath = true;
		} catch (Throwable t) {
			rabbitMqClientOnClasspath = false;
			LOG.log(
					Level.SEVERE,
					"TomcatRequestTrackingValve: RabbitMQ Java client (com.rabbitmq:amqp-client) is not on the classpath — "
							+ "NoClassDefFoundError when publishing. Copy only target/analytics-tomcat-access-valve-1.0.0.jar "
							+ "from tomcat-valve (mvn package shades amqp-client into that JAR). Remove any older thin valve JAR from lib/.",
					t);
		}
	}

	/**
	 * Values from {@code META-INF/analytics-valve.properties}, produced at valve build time from the main
	 * app's {@code application.properties}. Only fills fields still unset so {@code server.xml} wins.
	 */
	private void loadEmbeddedDefaults() {
		try (InputStream in = TomcatRequestTrackingValve.class.getResourceAsStream("/META-INF/analytics-valve.properties")) {
			if (in == null) {
				embeddedPropertiesOnClasspath = false;
				LOG.warning(
						"TomcatRequestTrackingValve: META-INF/analytics-valve.properties missing from JAR — "
								+ "Rabbit defaults from mini-analytics application.properties were not packaged. "
								+ "Rebuild with mvn package in tomcat-valve or set rabbit* in server.xml.");
				return;
			}
			embeddedPropertiesOnClasspath = true;
			Properties p = new Properties();
			p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
			if (isUnset(rabbitHost)) {
				rabbitHost = firstNonBlank(resolveProp(p, "valve.rabbit.host"));
			}
			if (rabbitPort == null) {
				String ps = resolveProp(p, "valve.rabbit.port");
				if (ps != null && !ps.isBlank()) {
					try {
						rabbitPort = Integer.parseInt(ps.trim());
					} catch (NumberFormatException e) {
						LOG.warning("TomcatRequestTrackingValve: invalid valve.rabbit.port in META-INF: " + ps);
					}
				}
			}
			if (isUnset(rabbitVirtualHost)) {
				rabbitVirtualHost = firstNonBlank(resolveProp(p, "valve.rabbit.virtual.host"));
			}
			if (isUnset(rabbitUsername)) {
				rabbitUsername = firstNonBlank(resolveProp(p, "valve.rabbit.username"));
			}
			if (rabbitPassword == null) {
				String rp = resolveProp(p, "valve.rabbit.password");
				if (rp != null) {
					rabbitPassword = rp;
				}
			}
			if (isUnset(rabbitExchange)) {
				rabbitExchange = firstNonBlank(resolveProp(p, "valve.rabbit.exchange"));
			}
			if (isUnset(rabbitRoutingKey)) {
				rabbitRoutingKey = firstNonBlank(resolveProp(p, "valve.rabbit.routing.key"));
			}
			if (embeddedConfigLooksUnfiltered()) {
				LOG.warning(
						"TomcatRequestTrackingValve: embedded Rabbit values still contain '@' — "
								+ "resource filtering did not run; rebuild the valve JAR from tomcat-valve with "
								+ "mini-analytics application.properties present (see pom property analytics.application.properties).");
			}
		} catch (IOException e) {
			embeddedPropertiesOnClasspath = false;
			LOG.log(Level.WARNING, "TomcatRequestTrackingValve: could not load META-INF/analytics-valve.properties", e);
		}
	}

	/** True if Maven never substituted {@code @property@} tokens (wrong build / missing filter file). */
	private boolean embeddedConfigLooksUnfiltered() {
		return containsMavenStyleToken(rabbitHost)
				|| containsMavenStyleToken(rabbitExchange)
				|| containsMavenStyleToken(rabbitRoutingKey)
				|| containsMavenStyleToken(rabbitVirtualHost)
				|| containsMavenStyleToken(rabbitUsername)
				|| (rabbitPassword != null && containsMavenStyleToken(rabbitPassword));
	}

	private static boolean containsMavenStyleToken(String s) {
		return s != null && s.indexOf('@') >= 0;
	}

	private static boolean isUnset(String s) {
		return s == null || s.isBlank();
	}

	private static String firstNonBlank(String s) {
		return isUnset(s) ? null : s;
	}

	/** Resolves {@code ${ENV}} and {@code ${ENV:default}} using {@link System#getenv(String)}. */
	static String resolvePlaceholders(String value) {
		if (value == null || value.isEmpty()) {
			return value;
		}
		String s = value;
		for (int guard = 0; guard < 16 && s.contains("${"); guard++) {
			int start = s.indexOf("${");
			int end = s.indexOf('}', start);
			if (end < 0) {
				break;
			}
			String inner = s.substring(start + 2, end);
			int colon = inner.indexOf(':');
			String name = colon >= 0 ? inner.substring(0, colon) : inner;
			String def = colon >= 0 ? inner.substring(colon + 1) : "";
			String env = System.getenv(name);
			String repl = (env != null && !env.isEmpty()) ? env : def;
			s = s.substring(0, start) + repl + s.substring(end + 1);
		}
		return s;
	}

	private static String resolveProp(Properties p, String key) {
		String v = p.getProperty(key);
		if (v == null) {
			return null;
		}
		v = v.trim();
		if (v.isEmpty()) {
			return null;
		}
		return resolvePlaceholders(v);
	}

	private void logConfigurationOnce() {
		if (loggedConfigOnce) {
			return;
		}
		loggedConfigOnce = true;
		if (!rabbitMqClientOnClasspath) {
			return;
		}
		if (!isRabbitConfigured()) {
			String hint = embeddedPropertiesOnClasspath
					? " Check rabbitHost, rabbitExchange, rabbitRoutingKey in server.xml or application.properties at valve build time."
					: " Rebuild the valve JAR (tomcat-valve mvn package) so META-INF/analytics-valve.properties is produced from mini-analytics application.properties, or set rabbit* in server.xml.";
			LOG.warning(
					"TomcatRequestTrackingValve: Rabbit is not configured — set rabbitHost, "
							+ "rabbitExchange, and rabbitRoutingKey (same as mini-analytics)."
							+ hint
							+ " Use the shaded valve JAR from mvn package (includes amqp-client).");
			return;
		}
		int port = getRabbitPort();
		String embedNote = embeddedPropertiesOnClasspath
				? " (defaults from application.properties baked into META-INF/analytics-valve.properties)"
				: "";
		LOG.info(() -> "TomcatRequestTrackingValve: publishing to amqp://" + rabbitHost + ":" + port
				+ " vhost=" + maskVhost(effectiveVirtualHost()) + " exchange=" + rabbitExchange + " routingKey="
				+ rabbitRoutingKey + " user=" + effectiveUsername() + embedNote);
	}

	private static String maskVhost(String v) {
		return v == null || v.isEmpty() ? "/" : v;
	}

	private String effectiveVirtualHost() {
		return isUnset(rabbitVirtualHost) ? "/" : rabbitVirtualHost;
	}

	private String effectiveUsername() {
		return isUnset(rabbitUsername) ? "guest" : rabbitUsername;
	}

	@Override
	public void invoke(Request request, Response response) throws IOException, ServletException {
		long t0 = System.nanoTime();
		try {
			getNext().invoke(request, response);
		} finally {
			if (rabbitMqClientOnClasspath && isRabbitConfigured()) {
				long durationMs = (System.nanoTime() - t0) / 1_000_000L;
				int statusCode = response.getStatus();
				if (statusCode <= 0) {
					statusCode = HttpServletResponse.SC_OK;
				}
				String uri = request.getRequestURI();
				String method = request.getMethod();
				String query = includeQueryString ? request.getQueryString() : null;
				String ctx = request.getContextPath() != null ? request.getContextPath() : "";
				String remote = request.getRemoteAddr() != null ? request.getRemoteAddr() : "";
				String occurredAt = Instant.now().toString();
				final int status = statusCode;
				ASYNC.execute(
						() -> publish(method, uri, query, status, durationMs, ctx, remote, occurredAt));
			}
		}
	}

	private boolean isRabbitConfigured() {
		return rabbitHost != null
				&& !rabbitHost.isBlank()
				&& rabbitExchange != null
				&& !rabbitExchange.isBlank()
				&& rabbitRoutingKey != null
				&& !rabbitRoutingKey.isBlank();
	}

	private void publish(
			String method,
			String requestUri,
			String queryString,
			int status,
			long durationMs,
			String contextPath,
			String remoteAddr,
			String occurredAtIso) {
		try {
			String json = buildEventIngestJson(
					method, requestUri, queryString, status, durationMs, contextPath, remoteAddr, occurredAtIso);
			byte[] body = json.getBytes(StandardCharsets.UTF_8);
			Map<String, Object> headers = new HashMap<>();
			headers.put(SPRING_TYPE_ID_HEADER, EVENT_INGEST_MESSAGE_CLASS);
			AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
					.contentType("application/json")
					.contentEncoding("UTF-8")
					.deliveryMode(2)
					.headers(headers)
					.build();
			synchronized (rabbitLock) {
				ensureConnection();
				Channel ch = null;
				try {
					ch = rabbitConnection.createChannel();
					/*
					 * Ensure the direct durable exchange exists (matches Spring DirectExchange). Without this,
					 * publishing before mini-analytics has started can close the channel or drop messages if
					 * nothing is bound yet.
					 */
					ch.exchangeDeclare(rabbitExchange, "direct", true);
					ch.basicPublish(rabbitExchange, rabbitRoutingKey, props, body);
				} finally {
					if (ch != null && ch.isOpen()) {
						try {
							ch.close();
						} catch (IOException | TimeoutException e) {
							LOG.log(Level.FINE, "closing Rabbit channel", e);
						}
					}
				}
			}
			publishFailures.set(0);
		} catch (Throwable t) {
			long n = publishFailures.incrementAndGet();
			if (n == 1 || n % 100 == 0) {
				LOG.log(
						Level.WARNING,
						"TomcatRequestTrackingValve: failed to publish to RabbitMQ (count=" + n + "): " + t,
						t);
			}
		}
	}

	private void ensureConnection() throws IOException, TimeoutException {
		if (rabbitConnection != null && rabbitConnection.isOpen()) {
			return;
		}
		if (rabbitConnection != null) {
			try {
				rabbitConnection.close();
			} catch (Exception ignored) {
				// continue
			}
			rabbitConnection = null;
		}
		ConnectionFactory factory = new ConnectionFactory();
		factory.setHost(rabbitHost.trim());
		factory.setPort(getRabbitPort());
		factory.setVirtualHost(effectiveVirtualHost());
		factory.setUsername(effectiveUsername());
		factory.setPassword(rabbitPassword != null ? rabbitPassword : "guest");
		factory.setConnectionTimeout(10_000);
		factory.setHandshakeTimeout(10_000);
		factory.setNetworkRecoveryInterval(5_000);
		factory.setAutomaticRecoveryEnabled(true);
		rabbitConnection = factory.newConnection();
		LOG.fine("TomcatRequestTrackingValve: new RabbitMQ connection opened");
	}

	static String buildEventIngestJson(
			String method,
			String requestUri,
			String queryString,
			int status,
			long durationMs,
			String contextPath,
			String remoteAddr,
			String occurredAtIso) {
		String userId =
				remoteAddr != null && !remoteAddr.isBlank() ? remoteAddr : "tomcat";
		String qsField;
		if (queryString == null || queryString.isEmpty()) {
			qsField = "null";
		} else {
			qsField = "\"" + jsonEscape(queryString) + "\"";
		}
		return String.format(
				Locale.US,
				"{\"eventType\":\"TOMCAT_HTTP\",\"userId\":\"%s\",\"timestamp\":\"%s\",\"httpMethod\":\"%s\","
						+ "\"httpRequestUri\":\"%s\",\"httpQueryString\":%s,\"httpStatus\":%d,\"httpDurationMs\":%d,"
						+ "\"httpContextPath\":\"%s\",\"httpRemoteAddr\":\"%s\"}",
				jsonEscape(userId),
				jsonEscape(occurredAtIso),
				jsonEscape(method),
				jsonEscape(requestUri),
				qsField,
				status,
				durationMs,
				jsonEscape(contextPath),
				jsonEscape(remoteAddr != null ? remoteAddr : ""));
	}

	static String jsonEscape(String s) {
		if (s == null) {
			return "";
		}
		return s.replace("\\", "\\\\").replace("\"", "\\\"");
	}
}
