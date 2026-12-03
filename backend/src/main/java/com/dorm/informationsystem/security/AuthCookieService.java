package com.dorm.informationsystem.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class AuthCookieService {

    public static final String NAME = "DORM_AUTH";

    @Value("${app.security.cookie-secure:false}")
    private boolean secure;

    @Value("${app.security.cookie-same-site:Lax}")
    private String sameSite;

    @Value("${app.security.jwt-minutes:480}")
    private long minutes;

    public void write(HttpServletResponse response, String token) {
        add(response, token, Duration.ofMinutes(minutes));
    }

    public void clear(HttpServletResponse response) {
        add(response, "", Duration.ZERO);
    }

    private void add(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(NAME, value)
                .httpOnly(true)      // JavaScript cannot read it (cannot be stolen with XSS)
                .secure(secure)
                .sameSite(sameSite)
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}