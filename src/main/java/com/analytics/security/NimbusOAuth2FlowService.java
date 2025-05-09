package com.analytics.security;

import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.http.Http5Utils;
import com.nimbusds.oauth2.sdk.AuthorizationCode;
import com.nimbusds.oauth2.sdk.AuthorizationCodeGrant;
import com.nimbusds.oauth2.sdk.AuthorizationGrant;
import com.nimbusds.oauth2.sdk.AuthorizationRequest;
import com.nimbusds.oauth2.sdk.ParseException;
import com.nimbusds.oauth2.sdk.ResponseType;
import com.nimbusds.oauth2.sdk.Scope;
import com.nimbusds.oauth2.sdk.TokenErrorResponse;
import com.nimbusds.oauth2.sdk.TokenRequest;
import com.nimbusds.oauth2.sdk.TokenResponse;
import com.nimbusds.oauth2.sdk.auth.ClientAuthentication;
import com.nimbusds.oauth2.sdk.auth.ClientSecretBasic;
import com.nimbusds.oauth2.sdk.auth.Secret;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import com.nimbusds.oauth2.sdk.id.ClientID;
import com.nimbusds.oauth2.sdk.id.State;
import com.nimbusds.oauth2.sdk.token.AccessToken;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import com.nimbusds.oauth2.sdk.token.Tokens;
import com.nimbusds.openid.connect.sdk.UserInfoRequest;
import com.nimbusds.openid.connect.sdk.UserInfoResponse;
import com.nimbusds.openid.connect.sdk.claims.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "analytics.oauth2", name = "enabled", havingValue = "true")
public class NimbusOAuth2FlowService {

	private final AnalyticsOAuth2Properties properties;
	private final JwtService jwtService;
	private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

	public NimbusOAuth2FlowService(AnalyticsOAuth2Properties properties, JwtService jwtService) {
		this.properties = properties;
		this.jwtService = jwtService;
	}

	public URI buildAuthorizationUri(HttpSession session) throws ParseException {
		ClientID clientId = new ClientID(properties.getClientId());
		URI redirect = URI.create(properties.getRedirectUri());
		Scope scope = buildScope();
		State state = new State(UUID.randomUUID().toString());
		session.setAttribute(OAuth2SessionKeys.OAUTH_STATE, state.getValue());

		AuthorizationRequest request = new AuthorizationRequest.Builder(
						new ResponseType(ResponseType.Value.CODE), clientId)
				.redirectionURI(redirect)
				.scope(scope)
				.state(state)
				.endpointURI(URI.create(properties.getAuthorizationUri()))
				.build();
		return request.toURI();
	}

	public void handleOAuthCallback(String code, String state, HttpServletRequest request, HttpServletResponse response)
			throws Exception {
		HttpSession session = request.getSession(true);
		String expected = (String) session.getAttribute(OAuth2SessionKeys.OAUTH_STATE);
		session.removeAttribute(OAuth2SessionKeys.OAUTH_STATE);
				if (expected == null || state == null || !expected.equals(state)) {
			throw new SecurityException("Invalid OAuth state");
		}

		AuthorizationCode ac = new AuthorizationCode(code);
		URI redirect = URI.create(properties.getRedirectUri());
		AuthorizationGrant grant = new AuthorizationCodeGrant(ac, redirect);
		ClientID clientId = new ClientID(properties.getClientId());
		ClientAuthentication clientAuth = new ClientSecretBasic(clientId, new Secret(properties.getClientSecret()));

		TokenRequest tokenRequest =
				new TokenRequest(URI.create(properties.getTokenUri()), clientAuth, grant);
		HTTPResponse httpResponse = Http5Utils.sendNimbus(tokenRequest.toHTTPRequest());
		TokenResponse tokenResponse = TokenResponse.parse(httpResponse);

		if (!tokenResponse.indicatesSuccess()) {
			TokenErrorResponse err = tokenResponse.toErrorResponse();
			throw new IllegalStateException("Token endpoint error: " + err.getErrorObject());
		}

		Tokens tokens = tokenResponse.toSuccessResponse().getTokens();
		AccessToken accessToken = tokens.getAccessToken();
		UserInfo userInfo = fetchUserInfo(accessToken);

		String subject = userInfo.getSubject().getValue();
		Map<String, Object> extra = new HashMap<>();
		String emailClaim = userInfo.getStringClaim("email");
		if (emailClaim != null) {
			extra.put("email", emailClaim);
		}
		String nameClaim = userInfo.getStringClaim("name");
		if (nameClaim != null) {
			extra.put("name", nameClaim);
		}

		String appJwt = jwtService.createToken(subject, extra);

		session.setAttribute(properties.getSessionJwtAttributeName(), appJwt);

		var authentication = new UsernamePasswordAuthenticationToken(
				subject, null, java.util.List.of(new SimpleGrantedAuthority("ROLE_USER")));
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);

		ResponseCookie cookie = ResponseCookie.from(properties.getJwtCookieName(), appJwt)
				.path("/")
				.httpOnly(true)
				.secure(properties.isCookieSecure())
				.sameSite("Lax")
				.maxAge(properties.getJwtTtl())
				.build();
		response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
	}

	private UserInfo fetchUserInfo(AccessToken accessToken) throws Exception {
		BearerAccessToken bearer = new BearerAccessToken(accessToken.getValue());
		HTTPResponse httpResponse =
				Http5Utils.sendNimbus(new UserInfoRequest(URI.create(properties.getUserInfoUri()), bearer).toHTTPRequest());
		UserInfoResponse userInfoResponse = UserInfoResponse.parse(httpResponse);
		if (!userInfoResponse.indicatesSuccess()) {
			throw new IllegalStateException("UserInfo error: " + userInfoResponse.toErrorResponse().getErrorObject());
		}
		return userInfoResponse.toSuccessResponse().getUserInfo();
	}

	private Scope buildScope() {
		String[] parts = java.util.Arrays.stream(properties.getScopes().split("[,\\s]+"))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.toArray(String[]::new);
		return new Scope(parts);
	}
}
