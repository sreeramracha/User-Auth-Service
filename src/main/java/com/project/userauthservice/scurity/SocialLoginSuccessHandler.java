package com.project.userauthservice.scurity;


import com.project.userauthservice.model.User;
import com.project.userauthservice.service.JwtService;
import com.project.userauthservice.service.SocialLoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class SocialLoginSuccessHandler implements AuthenticationSuccessHandler {
    private final SocialLoginService socialLoginService;
    private final JwtService jwtService;
    private final String frontendOrigin;

    public SocialLoginSuccessHandler(
            SocialLoginService socialLoginService,
            JwtService jwtService,
            @Value("${shopnest.frontend.origin:http://localhost:3000}") String frontendOrigin) {
        this.socialLoginService = socialLoginService;
        this.jwtService = jwtService;
        this.frontendOrigin = validateOrigin(frontendOrigin);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OAuth2AuthenticationToken login = (OAuth2AuthenticationToken) authentication;
        // "github" or "google", the name we gave the login in application.properties.
        String provider = login.getAuthorizedClientRegistrationId();
        // The person's id at that provider: GitHub's id, or Google's sub.
        String providerUserId = login.getName();

        User user = socialLoginService.findOrCreate(provider, providerUserId);

        String message = Base64.getEncoder().encodeToString(
                ("{\"type\":\"shopnest:google-oauth-success\",\"token\":\""
                        + jwtService.generateToken(user) + "\"}")
                        .getBytes(StandardCharsets.UTF_8));
        String targetOrigin = Base64.getEncoder().encodeToString(
                frontendOrigin.getBytes(StandardCharsets.UTF_8));
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Security-Policy",
                "default-src 'none'; script-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'");
        response.getWriter().write("""
                <!doctype html>
                <html><head><meta charset="utf-8"><title>Sign-in complete</title></head>
                <body><p>Sign-in complete. You can close this window.</p>
                <script>
                if (window.opener) {
                  window.opener.postMessage(JSON.parse(atob('%s')), atob('%s'));
                  window.close();
                }
                </script></body></html>
                """.formatted(message, targetOrigin));
    }

    private static String validateOrigin(String value) {
        try {
            URI origin = URI.create(value);
            boolean localHttp = "http".equals(origin.getScheme())
                    && ("localhost".equals(origin.getHost()) || "127.0.0.1".equals(origin.getHost()));
            boolean https = "https".equals(origin.getScheme());
            if ((!https && !localHttp) || origin.getHost() == null || origin.getUserInfo() != null
                    || (origin.getPath() != null
                            && !origin.getPath().isEmpty()
                            && !"/".equals(origin.getPath()))
                    || origin.getQuery() != null || origin.getFragment() != null) {
                throw new IllegalArgumentException(
                        "shopnest.frontend.origin must be an HTTPS origin (HTTP is allowed for localhost)");
            }
            return origin.getScheme() + "://" + origin.getRawAuthority();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid shopnest.frontend.origin; configure an HTTPS origin (HTTP is allowed for localhost)",
                    exception);
        }
    }
}