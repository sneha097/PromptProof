package com.promptproof.hrassist.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/** Protects the AI-backed chat endpoints (and the Gemini quota behind them) on a public demo. Off by default. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ChatRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ChatRateLimitFilter.class);

    private final boolean enabled;
    private final RateLimiter limiter;

    public ChatRateLimitFilter(@Value("${hrassist.rate-limit.enabled:false}") boolean enabled,
                               @Value("${hrassist.rate-limit.per-client-per-minute:20}") int perClientPerMinute,
                               @Value("${hrassist.rate-limit.global-per-day:200}") int globalPerDay) {
        this.enabled = enabled;
        this.limiter = new RateLimiter(perClientPerMinute, globalPerDay, Instant::now);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !"POST".equals(request.getMethod()) || !request.getRequestURI().startsWith("/api/v1/chat");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RateLimiter.Decision decision = limiter.tryAcquire(request.getRemoteAddr());
        if (decision.allowed()) {
            chain.doFilter(request, response);
            return;
        }
        log.info("Rate limited {} on {}: {}", request.getRemoteAddr(), request.getRequestURI(), decision.reason());
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"title\":\"Too many requests\",\"status\":429,\"detail\":\""
                + decision.reason() + "\",\"instance\":\"" + request.getRequestURI() + "\"}");
    }
}