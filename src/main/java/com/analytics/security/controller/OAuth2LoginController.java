package com.analytics.security.controller;

import com.analytics.constant.AppConstants;
import com.analytics.exception.BusinessException;
import com.analytics.http.SystemErrorCode;
import com.analytics.security.flow.NimbusOAuth2FlowService;
import com.nimbusds.oauth2.sdk.ParseException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Slf4j
@Controller
@ConditionalOnProperty(prefix = "analytics.oauth2", name = "enabled", havingValue = "true")
public class OAuth2LoginController {

	private final NimbusOAuth2FlowService nimbusOAuth2FlowService;

	public OAuth2LoginController(NimbusOAuth2FlowService nimbusOAuth2FlowService) {
		this.nimbusOAuth2FlowService = nimbusOAuth2FlowService;
	}

	@GetMapping("/oauth2/authorization")
	public void authorization(HttpSession session, HttpServletResponse response) throws IOException {
		try {
			URI uri = nimbusOAuth2FlowService.buildAuthorizationUri(session);
			response.sendRedirect(uri.toString());
		} catch (ParseException e) {
			log.error("OAuth authorization URI build failed: {}", e.getMessage(), e);
			response.sendRedirect(loginErrorRedirect(AppConstants.LOGIN_ERROR_OAUTH_CONFIG));
		} catch (BusinessException e) {
			log.error("OAuth authorization failed [{}]: {}", e.getCode(), e.getMessage(), e);
			String error = e.getErrorCode() == SystemErrorCode.OAUTH_CONFIG_ERROR
					? AppConstants.LOGIN_ERROR_OAUTH_CONFIG
					: AppConstants.LOGIN_ERROR_OAUTH_FAILED;
			response.sendRedirect(loginErrorRedirect(error));
		}
	}

	@GetMapping("/oauth2/callback")
	public void callback(
			@RequestParam(required = false) String code,
			@RequestParam(required = false) String state,
			@RequestParam(required = false) String error,
			HttpServletRequest request,
			HttpServletResponse response)
			throws IOException {
		if (error != null) {
			response.sendRedirect(loginErrorRedirect(error));
			return;
		}
		try {
			nimbusOAuth2FlowService.handleOAuthCallback(code, state, request, response);
			response.sendRedirect(AppConstants.PATH_INSIGHTS_HTML);
		} catch (BusinessException e) {
			response.sendRedirect(loginErrorRedirect(AppConstants.LOGIN_ERROR_OAUTH_FAILED));
		} catch (Exception e) {
			log.error("OAuth callback failed unexpectedly: {}", e.getMessage(), e);
			response.sendRedirect(loginErrorRedirect(AppConstants.LOGIN_ERROR_OAUTH_FAILED));
		}
	}

	private static String loginErrorRedirect(String error) {
		return AppConstants.PATH_LOGIN_HTML
				+ "?"
				+ AppConstants.LOGIN_ERROR_QUERY_PARAM
				+ "="
				+ URLEncoder.encode(error, StandardCharsets.UTF_8);
	}
}
