package com.analytics.config;

import java.time.Duration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Setter
@Getter
@ConfigurationProperties(prefix = "analytics.oauth2")
public class AnalyticsOAuth2Properties {

	/** Off unless explicitly enabled in application.properties. */
	private boolean enabled = false;
	private String clientId;
	private String clientSecret;
	private String authorizationUri;
	private String tokenUri;
	private String userInfoUri;
	/** Registered redirect URI (must match IdP app registration exactly). */
	private String redirectUri;
	/** Space- or comma-separated scopes, e.g. openid profile email */
	private String scopes = "openid profile email";
	/** HMAC key for HS256 app JWT (at least 32 bytes / characters recommended). */
	private String jwtSigningSecret;
	private Duration jwtTtl = Duration.ofHours(8);
	private String jwtCookieName = "ANALYTICS_JWT";
	private String issuer = "mini-analytics";
	/** Session attribute holding the serialized app JWT (re-verified each request). */
	private String sessionJwtAttributeName = "ANALYTICS_SESSION_JWT";
	private boolean cookieSecure = false;

}
