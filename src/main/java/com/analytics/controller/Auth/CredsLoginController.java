package com.analytics.controller.Auth;

import com.analytics.config.AnalyticsOAuth2Properties;
import com.analytics.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.auth.InvalidCredentialsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Controller
public class CredsLoginController {

    private final JwtService jwtService;
    private final AnalyticsOAuth2Properties properties;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    CredsLoginController(JwtService jwtService, AnalyticsOAuth2Properties properties) {
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @PostMapping("/loginWithCreds")
    public void callback(
            @RequestParam String username,
            @RequestParam String password
            ,
            HttpServletRequest request,
            HttpServletResponse response
    )
            throws IOException {
        try {
            log.info("Inside loginWithCreds controller");
            if (username.equals("admin") && password.equals("admin")) {
                Map<String, Object> extra = new HashMap<>();
                setTokenInSession(username, extra, request, response);
                response.sendRedirect("/insights.html");
            } else {
                throw new InvalidCredentialsException("Username or Password is wrong");
            }
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            response.sendRedirect(
                    "/login.html?error="
                            + URLEncoder.encode("oauth_failed", StandardCharsets.UTF_8));
        }
    }


    public void setTokenInSession(String subject, Map<String, Object> extra, HttpServletRequest request, HttpServletResponse response) {

        HttpSession session = request.getSession();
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
}
