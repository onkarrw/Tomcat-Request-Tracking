package com.analytics.constant;

/**
 * Centralized application constants. Prefer these over scattered string literals.
 */
public final class AppConstants {

	private AppConstants() {}

	// --- Auth / session ---
	public static final String OAUTH_STATE_SESSION_KEY = "ANALYTICS_OAUTH_STATE";
	public static final String ROLE_USER = "ROLE_USER";
	public static final String BEARER_PREFIX = "Bearer ";
	public static final String COOKIE_PATH = "/";
	public static final String COOKIE_SAME_SITE_LAX = "Lax";

	// --- Demo credentials login (unchanged behaviour) ---
	public static final String DEMO_USERNAME = "admin";
	public static final String DEMO_PASSWORD = "admin";

	// --- Paths ---
	public static final String PATH_LOGIN_HTML = "/login.html";
	public static final String PATH_LOGIN = "/login";
	public static final String PATH_LOGIN_WITH_CREDS = "/loginWithCreds";
	public static final String PATH_INSIGHTS_HTML = "/insights.html";
	public static final String PATH_OAUTH2_PREFIX = "/oauth2/";
	public static final String PATH_ERROR = "/error";
	public static final String PATH_HEALTH = "/health";
	public static final String PATH_FAVICON = "/favicon.ico";
	public static final String PATH_STATS = "/stats";
	public static final String PATH_EVENTS_RECENT = "/events/recent";
	public static final String PATH_EVENTS_HTTP_PATHS = "/events/http-paths";

	// --- Login error query values (must stay stable for the UI) ---
	public static final String LOGIN_ERROR_OAUTH_FAILED = "oauth_failed";
	public static final String LOGIN_ERROR_OAUTH_CONFIG = "oauth_config";
	public static final String LOGIN_ERROR_QUERY_PARAM = "error";

	// --- JWT / OIDC claim names ---
	public static final String CLAIM_EMAIL = "email";
	public static final String CLAIM_NAME = "name";

	// --- HTTP / JSON ---
	public static final String CONTENT_TYPE_JSON = "application/json";
	public static final String UNAUTHORIZED_JSON = "{\"error\":\"unauthorized\"}";
	public static final String ACCEPT_HEADER = "Accept";
}
