package com.biovote.security.filter;

import com.biovote.common.response.ApiErrorResponse;
import com.biovote.config.BioVoteProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final BioVoteProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();

    public RateLimitFilter(BioVoteProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        int limit = resolveLimit(path);
        if (limit <= 0) {
            filterChain.doFilter(request, response);
            return;
        }

        String bucketKey = resolveClientKey(request) + ":" + resolveBucket(path);
        long now = System.currentTimeMillis();

        if (!tryAcquire(bucketKey, limit, now)) {
            if (path.startsWith("/api/")) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ApiErrorResponse error = ApiErrorResponse.of(
                        HttpStatus.TOO_MANY_REQUESTS.value(),
                        "RATE_LIMIT_EXCEEDED",
                        "Too many requests. Please wait a minute before trying again.",
                        path
                );
                objectMapper.writeValue(response.getWriter(), error);
            } else {
                response.sendError(HttpStatus.TOO_MANY_REQUESTS.value(), "Too many requests");
            }
            return;
        }

        filterChain.doFilter(request, response);
    }

    private int resolveLimit(String path) {
        if (path.equals("/login") || path.equals("/register") || path.equals("/register-organization")
                || path.equals("/account/password")
                || path.startsWith("/api/v1/auth/") || path.equals("/api/v1/organization-applications")) {
            return properties.getRateLimit().getAuthRequestsPerMinute();
        }
        if (path.startsWith("/api/v1/webauthn/")
                || path.equals("/api/v1/voting/biometric/options")
                || path.equals("/api/v1/voting/authorize")) {
            return properties.getRateLimit().getBiometricRequestsPerMinute();
        }
        return -1;
    }

    private String resolveBucket(String path) {
        if (path.startsWith("/api/v1/webauthn/")
                || path.startsWith("/api/v1/voting/biometric/")
                || path.startsWith("/api/v1/voting/authorize")) {
            return "biometric";
        }
        return "auth";
    }

    private String resolveClientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private boolean tryAcquire(String key, int limit, long now) {
        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = now - WINDOW_MILLIS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
