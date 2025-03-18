package com.analytics.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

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

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getClientId() {
		return clientId;
	}

	public void setClientId(String clientId) {
		this.clientId = clientId;
	}

	public String getClientSecret() {
		return clientSecret;
	}

	public void setClientSecret(String clientSecret) {
		this.clientSecret = clientSecret;
	}

	public String getAuthorizationUri() {
		return authorizationUri;
	}

	public void setAuthorizationUri(String authorizationUri) {
		this.authorizationUri = authorizationUri;
	}

	public String getTokenUri() {
		return tokenUri;
	}

	public void setTokenUri(String tokenUri) {
		this.tokenUri = tokenUri;
	}

	public String getUserInfoUri() {
		return userInfoUri;
	}

	public void setUserInfoUri(String userInfoUri) {
		this.userInfoUri = userInfoUri;
	}

	public String getRedirectUri() {
		return redirectUri;
	}

	public void setRedirectUri(String redirectUri) {
		this.redirectUri = redirectUri;
	}

	public String getScopes() {
		return scopes;
	}

	public void setScopes(String scopes) {
		this.scopes = scopes;
	}

	public String getJwtSigningSecret() {
		return jwtSigningSecret;
	}

	public void setJwtSigningSecret(String jwtSigningSecret) {
		this.jwtSigningSecret = jwtSigningSecret;
	}

	public Duration getJwtTtl() {
		return jwtTtl;
	}

	public void setJwtTtl(Duration jwtTtl) {
		this.jwtTtl = jwtTtl;
	}

	public String getJwtCookieName() {
		return jwtCookieName;
	}

	public void setJwtCookieName(String jwtCookieName) {
		this.jwtCookieName = jwtCookieName;
	}

	public String getIssuer() {
		return issuer;
	}

	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	public String getSessionJwtAttributeName() {
		return sessionJwtAttributeName;
	}

	public void setSessionJwtAttributeName(String sessionJwtAttributeName) {
		this.sessionJwtAttributeName = sessionJwtAttributeName;
	}

	public boolean isCookieSecure() {
		return cookieSecure;
	}

	public void setCookieSecure(boolean cookieSecure) {
		this.cookieSecure = cookieSecure;
	}
}
