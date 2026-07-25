package com.analytics.security.controller;

import com.analytics.constant.AppConstants;
import com.analytics.security.flow.CredsLoginFlowService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Slf4j
@Controller
public class CredsLoginController {

	private final CredsLoginFlowService credsLoginFlowService;

	CredsLoginController(CredsLoginFlowService credsLoginFlowService) {
		this.credsLoginFlowService = credsLoginFlowService;
	}

	@PostMapping(AppConstants.PATH_LOGIN_WITH_CREDS)
	public void login(
			@RequestParam String username,
			@RequestParam String password,
			HttpServletRequest request,
			HttpServletResponse response)
			throws IOException {
		try {
			credsLoginFlowService.login(username, password, request, response);
			response.sendRedirect(AppConstants.PATH_INSIGHTS_HTML);
		} catch (Exception e) {
			log.warn("Credentials login failed: {}", e.getMessage()); // keep redirect behavior unchanged
			response.sendRedirect(
					AppConstants.PATH_LOGIN_HTML
							+ "?"
							+ AppConstants.LOGIN_ERROR_QUERY_PARAM
							+ "="
							+ URLEncoder.encode(AppConstants.LOGIN_ERROR_OAUTH_FAILED, StandardCharsets.UTF_8));
		}
	}
}
