package com.analytics.security;

import com.analytics.config.AnalyticsInternalIngestProperties;
import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.constant.AppConstants;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "analytics.oauth2", name = "enabled", havingValue = "true")
public class JwtSessionEnforcementFilter extends OncePerRequestFilter {

	private final AnalyticsOAuth2Properties properties;
	private final JwtService jwtService;
	private final AnalyticsInternalIngestProperties internalIngestProperties;
	private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

	public JwtSessionEnforcementFilter(
			AnalyticsOAuth2Properties properties,
			JwtService jwtService,
			AnalyticsInternalIngestProperties internalIngestProperties) {
		this.properties = properties;
		this.jwtService = jwtService;
		this.internalIngestProperties = internalIngestProperties;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		if (shouldSkip(request)) {
			filterChain.doFilter(request, response);
			return;
		}

		String bearerJwt = readBearerToken(request);
		String cookieJwt = readCookie(request, properties.getJwtCookieName());
		HttpSession session = request.getSession(false);
		String sessionJwt =
				session == null ? null : (String) session.getAttribute(properties.getSessionJwtAttributeName());

		String jwt = firstNonBlank(bearerJwt, sessionJwt, cookieJwt);
		if (jwt == null || jwt.isBlank()) {
			deny(request, response);
			return;
		}

		if (sessionJwt != null
				&& !sessionJwt.isBlank()
				&& cookieJwt != null
				&& !cookieJwt.isBlank()
				&& !sessionJwt.equals(cookieJwt)) {
			log.warn("Session/cookie JWT mismatch; invalidating session");
			if (session != null) {
				session.invalidate();
			}
			deny(request, response);
			return;
		}

		try {
			JWTClaimsSet claims = jwtService.parseAndVerify(jwt);
			String subject = claims.getSubject();
			var authentication = new UsernamePasswordAuthenticationToken(
					subject, null, List.of(new SimpleGrantedAuthority(AppConstants.ROLE_USER)));
			authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(authentication);
			SecurityContextHolder.setContext(context);
			HttpSession syncSession = request.getSession(true);
			syncSession.setAttribute(properties.getSessionJwtAttributeName(), jwt);
			securityContextRepository.saveContext(context, request, response);
		} catch (Exception e) {
			log.warn("JWT verification failed: {}", e.getMessage());
			HttpSession toKill = request.getSession(false);
			if (toKill != null) {
				toKill.invalidate();
			}
			deny(request, response);
			return;
		}

		filterChain.doFilter(request, response);
	}

	private static String firstNonBlank(String a, String b, String c) {
		if (a != null && !a.isBlank()) {
			return a;
		}
		if (b != null && !b.isBlank()) {
			return b;
		}
		if (c != null && !c.isBlank()) {
			return c;
		}
		return null;
	}

	private static String readBearerToken(HttpServletRequest request) {
		String h = request.getHeader("Authorization");
		if (h == null) {
			return null;
		}
		if (h.regionMatches(true, 0, AppConstants.BEARER_PREFIX, 0, AppConstants.BEARER_PREFIX.length())) {
			String t = h.substring(AppConstants.BEARER_PREFIX.length()).trim();
			return t.isEmpty() ? null : t;
		}
		return null;
	}

	private boolean shouldSkip(HttpServletRequest request) {
		String path = request.getRequestURI();
		String contextPath = request.getContextPath();
		if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
			path = path.substring(contextPath.length());
		}
		if (!path.startsWith("/")) {
			path = "/" + path;
		}

		if (path.equals(AppConstants.PATH_LOGIN_HTML)
				|| path.equals(AppConstants.PATH_LOGIN)
				|| path.equals(AppConstants.PATH_LOGIN_WITH_CREDS)
				|| path.startsWith(AppConstants.PATH_OAUTH2_PREFIX)
				|| path.equals(AppConstants.PATH_ERROR)
				|| path.equals(AppConstants.PATH_HEALTH)
				|| path.equals(AppConstants.PATH_FAVICON)) {
			return true;
		}

		if (internalIngestProperties.isEnabled() && path.equals(internalIngestProperties.getPath())) {
			return true;
		}

		try {
			String callbackPath = URI.create(properties.getRedirectUri()).getPath();
			if (callbackPath != null && path.equals(callbackPath)) {
				return true;
			}
		} catch (Exception ignored) {
			// fall through
		}

		return false;
	}

	private static String readCookie(HttpServletRequest request, String name) {
		if (request.getCookies() == null) {
			return null;
		}
		for (var c : request.getCookies()) {
			if (name.equals(c.getName())) {
				return c.getValue();
			}
		}
		return null;
	}

	private void deny(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (wantsJson(request)) {
			response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
			response.setContentType(AppConstants.CONTENT_TYPE_JSON);
			response.getWriter().write(AppConstants.UNAUTHORIZED_JSON);
			return;
		}
		response.sendRedirect(AppConstants.PATH_LOGIN_HTML);
	}

	private boolean wantsJson(HttpServletRequest request) {
		if (HttpMethod.GET.matches(request.getMethod())) {
			String uri = request.getRequestURI();
			if (uri.endsWith(AppConstants.PATH_STATS)
					|| uri.contains(AppConstants.PATH_EVENTS_RECENT)
					|| uri.contains(AppConstants.PATH_EVENTS_HTTP_PATHS)) {
				return true;
			}
		}
		String accept = request.getHeader(AppConstants.ACCEPT_HEADER);
		return accept != null && accept.contains(AppConstants.CONTENT_TYPE_JSON);
	}
}
