package com.promptproof.backend.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

/**
 * Public-demo mode: visitors can read everything and leave feedback, but cannot change data or start
 * AI-consuming runs, unless the request carries the admin token. Off by default.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class DemoGuardFilter extends OncePerRequestFilter {

    static final String ADMIN_HEADER = "X-Admin-Token";
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final boolean readOnly;
    private final byte[] adminToken;

    public DemoGuardFilter(@Value("${promptproof.demo.read-only:false}") boolean readOnly,
                           @Value("${promptproof.demo.admin-token:}") String adminToken) {
        this.readOnly = readOnly;
        this.adminToken = adminToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        boolean visitorFeedback = "POST".equals(method) && "/api/v1/feedback".equals(uri);
        return !readOnly || READ_METHODS.contains(method) || !uri.startsWith("/api/") || visitorFeedback;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isAdmin(request)) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(403);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"title\":\"Read-only demo\",\"status\":403,"
                + "\"detail\":\"This is a read-only public demo: browsing and feedback work, changes are disabled.\","
                + "\"instance\":\"" + request.getRequestURI() + "\"}");
    }

    /** Constant-time comparison: response timing reveals nothing about how much of a guess was right. */
    private boolean isAdmin(HttpServletRequest request) {
        String supplied = request.getHeader(ADMIN_HEADER);
        return adminToken.length > 0 && supplied != null
                && MessageDigest.isEqual(adminToken, supplied.getBytes(StandardCharsets.UTF_8));
    }
}