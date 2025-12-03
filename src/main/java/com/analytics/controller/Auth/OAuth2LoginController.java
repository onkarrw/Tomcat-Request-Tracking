package com.analytics.controller.Auth;

import com.analytics.security.NimbusOAuth2FlowService;
import com.nimbusds.oauth2.sdk.ParseException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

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
			response.sendRedirect("/login.html?error=" + URLEncoder.encode("oauth_config", StandardCharsets.UTF_8));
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
			response.sendRedirect(
					"/login.html?error=" + URLEncoder.encode(error, StandardCharsets.UTF_8));
			return;
		}
		try {
			nimbusOAuth2FlowService.handleOAuthCallback(code, state, request, response);
			response.sendRedirect("/insights.html");
		} catch (Exception e) {
			response.sendRedirect(
					"/login.html?error="
							+ URLEncoder.encode("oauth_failed", StandardCharsets.UTF_8));
		}
	}
}
