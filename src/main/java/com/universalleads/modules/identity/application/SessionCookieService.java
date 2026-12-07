package com.universalleads.modules.identity.application;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class SessionCookieService {

    private final String cookieName;
    private final boolean secure;
    private final Duration maxAge;

    public SessionCookieService(
            @Value("${app.security.cookie-name}") String cookieName,
            @Value("${app.security.secure-cookie}") boolean secure,
            @Value("${app.security.session-hours}") long sessionHours
    ) {
        this.cookieName = cookieName;
        this.secure = secure;
        this.maxAge = Duration.ofHours(sessionHours);
    }

    public void write(HttpServletResponse response, String rawToken) {
        ResponseCookie cookie = ResponseCookie.from(cookieName, rawToken)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clear(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(cookieName, "")
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
