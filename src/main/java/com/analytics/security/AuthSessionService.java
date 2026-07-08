package com.analytics.security;

import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.constant.AppConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

/**
 * Shared session establishment used by all login flows (OAuth, credentials, etc.).
 */
@Slf4j
@Service
public class AuthSessionService {

	private final JwtService jwtService;
	private final AnalyticsOAuth2Properties properties;
	private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

	public AuthSessionService(JwtService jwtService, AnalyticsOAuth2Properties properties) {
		this.jwtService = jwtService;
		this.properties = properties;
	}

	/**
	 * Creates an app JWT, stores it in the HTTP session, sets the Spring Security context,
	 * and writes the JWT cookie — same behaviour as the previous duplicated helpers.
	 */
	public void setTokenInSession(
			String subject,
			Map<String, Object> extra,
			HttpServletRequest request,
			HttpServletResponse response) {
		HttpSession session = request.getSession();
		String appJwt = jwtService.createToken(subject, extra);

		session.setAttribute(properties.getSessionJwtAttributeName(), appJwt);

		var authentication = new UsernamePasswordAuthenticationToken(
				subject, null, List.of(new SimpleGrantedAuthority(AppConstants.ROLE_USER)));
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);

		ResponseCookie cookie = ResponseCookie.from(properties.getJwtCookieName(), appJwt)
				.path(AppConstants.COOKIE_PATH)
				.httpOnly(true)
				.secure(properties.isCookieSecure())
				.sameSite(AppConstants.COOKIE_SAME_SITE_LAX)
				.maxAge(properties.getJwtTtl())
				.build();
		response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

		log.info("Authenticated session established for subject={}", subject);
	}
}
