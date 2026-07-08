package com.analytics.security.flow;

import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.constant.AppConstants;
import com.analytics.exception.BusinessException;
import com.analytics.http.Http5Utils;
import com.analytics.http.SystemErrorCode;
import com.analytics.security.AbstractAuthFlowService;
import com.analytics.security.AuthSessionService;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(prefix = "analytics.oauth2", name = "enabled", havingValue = "true")
public class NimbusOAuth2FlowService extends AbstractAuthFlowService {

	private final AnalyticsOAuth2Properties properties;

	public NimbusOAuth2FlowService(AnalyticsOAuth2Properties properties, AuthSessionService authSessionService) {
		super(authSessionService);
		this.properties = properties;
	}

	public URI buildAuthorizationUri(HttpSession session) throws ParseException {
		ClientID clientId = new ClientID(properties.getClientId());
		URI redirect = URI.create(properties.getRedirectUri());
		Scope scope = buildScope();
		State state = new State(UUID.randomUUID().toString());
		session.setAttribute(AppConstants.OAUTH_STATE_SESSION_KEY, state.getValue());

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
		String expected = (String) session.getAttribute(AppConstants.OAUTH_STATE_SESSION_KEY);
		session.removeAttribute(AppConstants.OAUTH_STATE_SESSION_KEY);
		if (expected == null || state == null || !expected.equals(state)) {
			log.warn("OAuth callback rejected: invalid state");
			throw new BusinessException(
					"Invalid OAuth state",
					SystemErrorCode.OAUTH_INVALID_STATE,
					HttpStatus.UNAUTHORIZED.value());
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
			log.warn("OAuth token endpoint error: {}", err.getErrorObject());
			throw new BusinessException(
					"Token endpoint error: " + err.getErrorObject(),
					SystemErrorCode.OAUTH_TOKEN_EXCHANGE_FAILED,
					HttpStatus.BAD_GATEWAY.value());
		}

		Tokens tokens = tokenResponse.toSuccessResponse().getTokens();
		AccessToken accessToken = tokens.getAccessToken();
		UserInfo userInfo = fetchUserInfo(accessToken);

		String subject = userInfo.getSubject().getValue();
		Map<String, Object> extra = new HashMap<>();
		String emailClaim = userInfo.getStringClaim(AppConstants.CLAIM_EMAIL);
		if (emailClaim != null) {
			extra.put(AppConstants.CLAIM_EMAIL, emailClaim);
		}
		String nameClaim = userInfo.getStringClaim(AppConstants.CLAIM_NAME);
		if (nameClaim != null) {
			extra.put(AppConstants.CLAIM_NAME, nameClaim);
		}
		establishSession(subject, extra, request, response);
	}

	private UserInfo fetchUserInfo(AccessToken accessToken) throws Exception {
		BearerAccessToken bearer = new BearerAccessToken(accessToken.getValue());
		HTTPResponse httpResponse =
				Http5Utils.sendNimbus(new UserInfoRequest(URI.create(properties.getUserInfoUri()), bearer).toHTTPRequest());
		UserInfoResponse userInfoResponse = UserInfoResponse.parse(httpResponse);
		if (!userInfoResponse.indicatesSuccess()) {
			log.warn("OAuth UserInfo error: {}", userInfoResponse.toErrorResponse().getErrorObject());
			throw new BusinessException(
					"UserInfo error: " + userInfoResponse.toErrorResponse().getErrorObject(),
					SystemErrorCode.OAUTH_USERINFO_FAILED,
					HttpStatus.BAD_GATEWAY.value());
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
