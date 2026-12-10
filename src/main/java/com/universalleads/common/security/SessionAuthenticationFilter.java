package com.universalleads.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final SessionResolver sessionResolver;
    private final String cookieName;

    public SessionAuthenticationFilter(SessionResolver sessionResolver,
                                        @Value("${app.security.cookie-name}") String cookieName) {
        this.sessionResolver = sessionResolver;
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        CorrelationContext.start();
        try {
            String rawToken = readCookie(request);
            if (rawToken != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                SessionResolver.ResolvedSession session = sessionResolver.resolve(rawToken);
                if (session != null) {
                    CurrentPrincipal principal = new CurrentPrincipal(
                            session.userId(), session.email(), session.sessionId(), session.activeTenantId());
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
                    SecurityContextHolder.setContext(context);
                    TenantContext.set(session.activeTenantId());
                    MDC.put("userId", session.userId().toString());
                    if (session.activeTenantId() != null) {
                        MDC.put("tenantId", session.activeTenantId().toString());
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
            TenantContext.clear();
            MDC.remove("userId");
            MDC.remove("tenantId");
            CorrelationContext.clear();
        }
    }

    private String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies)
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse(null);
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }
}
