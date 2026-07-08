package com.analytics.config;

import com.analytics.constant.AppConstants;
import com.analytics.security.JwtSessionEnforcementFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			AnalyticsOAuth2Properties oauth2Properties,
			AnalyticsInternalIngestProperties internalIngestProperties,
			ObjectProvider<JwtSessionEnforcementFilter> jwtSessionEnforcementFilter)
			throws Exception {

		if (!oauth2Properties.isEnabled()) {
			http.csrf(AbstractHttpConfigurer::disable)
					.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
			return http.build();
		}

		List<String> csrfIgnore = new ArrayList<>();
		csrfIgnore.add("/oauth2/callback");
		if (internalIngestProperties.isEnabled()) {
			csrfIgnore.add(internalIngestProperties.getPath());
		}
		//		http.csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
		//				.ignoringRequestMatchers(csrfIgnore.toArray(String[]::new)));
		http.csrf(AbstractHttpConfigurer::disable);
		http.authorizeHttpRequests(auth -> {
			auth.requestMatchers(
							AppConstants.PATH_LOGIN_HTML,
							AppConstants.PATH_LOGIN_WITH_CREDS,
							AppConstants.PATH_LOGIN,
							"/oauth2/**",
							AppConstants.PATH_ERROR,
							AppConstants.PATH_HEALTH,
							AppConstants.PATH_FAVICON)
					.permitAll();
			if (internalIngestProperties.isEnabled()) {
				auth.requestMatchers(HttpMethod.POST, internalIngestProperties.getPath()).permitAll();
			}
			auth.requestMatchers(
							HttpMethod.GET,
							AppConstants.PATH_STATS,
							AppConstants.PATH_EVENTS_RECENT,
							AppConstants.PATH_EVENTS_HTTP_PATHS)
					.authenticated();
			auth.requestMatchers("/*.html").authenticated();
			auth.anyRequest().authenticated();
		});

		http.exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint()));
		jwtSessionEnforcementFilter.ifAvailable(f -> http.addFilterBefore(f, AuthorizationFilter.class));

		return http.build();
	}

	private AuthenticationEntryPoint authenticationEntryPoint() {
		return (HttpServletRequest request,
				HttpServletResponse response,
				org.springframework.security.core.AuthenticationException authException) -> {
			if (wantsJson(request)) {
				response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				response.setContentType(AppConstants.CONTENT_TYPE_JSON);
				response.getWriter().write(AppConstants.UNAUTHORIZED_JSON);
				return;
			}
			response.sendRedirect(AppConstants.PATH_LOGIN_HTML);
		};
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
