package com.analytics.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import com.analytics.security.JwtSessionEnforcementFilter;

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
			auth.requestMatchers("/login.html", "/loginWithCreds", "/login", "/oauth2/**", "/error", "/health", "/favicon.ico")
					.permitAll();
			if (internalIngestProperties.isEnabled()) {
				auth.requestMatchers(HttpMethod.POST, internalIngestProperties.getPath()).permitAll();
			}
			auth.requestMatchers(HttpMethod.GET, "/stats", "/events/recent", "/events/http-paths")
					.authenticated();
			auth.requestMatchers("/*.html").authenticated();
			auth.anyRequest().authenticated();
		});

		http.exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint()));
		jwtSessionEnforcementFilter.ifAvailable(f -> http.addFilterBefore(f, AuthorizationFilter.class));

		return http.build();
	}

	private AuthenticationEntryPoint authenticationEntryPoint() {
		return (HttpServletRequest request, HttpServletResponse response, org.springframework.security.core.AuthenticationException authException) -> {
			if (wantsJson(request)) {
				response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				response.setContentType("application/json");
				response.getWriter().write("{\"error\":\"unauthorized\"}");
				return;
			}
			response.sendRedirect("/login.html");
		};
	}

	private boolean wantsJson(HttpServletRequest request) {
		if (HttpMethod.GET.matches(request.getMethod())) {
			String uri = request.getRequestURI();
			if (uri.endsWith("/stats") || uri.contains("/events/recent") || uri.contains("/events/http-paths")) {
				return true;
			}
		}
		String accept = request.getHeader("Accept");
		return accept != null && accept.contains("application/json");
	}
}
