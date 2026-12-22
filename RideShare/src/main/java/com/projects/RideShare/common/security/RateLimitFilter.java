package com.projects.RideShare.common.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final Set<String> AUTH_PATHS = Set.of(
            "/auth/login",
            "/auth/register",
            "/auth/google-login"
    );

    private final boolean enabled;
    private final long authCapacity;
    private final long authRefillTokens;
    private final long authRefillSeconds;
    private final long bookingCapacity;
    private final long bookingRefillTokens;
    private final long bookingRefillSeconds;

    // Simple in-memory buckets (per server instance; resets on restart)
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.auth.capacity:10}") long authCapacity,
            @Value("${app.rate-limit.auth.refill-tokens:10}") long authRefillTokens,
            @Value("${app.rate-limit.auth.refill-seconds:60}") long authRefillSeconds,
            @Value("${app.rate-limit.booking.capacity:20}") long bookingCapacity,
            @Value("${app.rate-limit.booking.refill-tokens:20}") long bookingRefillTokens,
            @Value("${app.rate-limit.booking.refill-seconds:60}") long bookingRefillSeconds) {
        this.enabled = enabled;
        this.authCapacity = authCapacity;
        this.authRefillTokens = authRefillTokens;
        this.authRefillSeconds = authRefillSeconds;
        this.bookingCapacity = bookingCapacity;
        this.bookingRefillTokens = bookingRefillTokens;
        this.bookingRefillSeconds = bookingRefillSeconds;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (!enabled || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        boolean isAuthEndpoint = AUTH_PATHS.contains(path);
        boolean isBookingEndpoint = "/bookings".equals(path);

        if (!isAuthEndpoint && !isBookingEndpoint) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = resolveBucketKey(request, path, isBookingEndpoint);
        Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(isAuthEndpoint));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long nanosToWait = probe.getNanosToWaitForRefill();
        long retryAfterSeconds = Math.max(1L, (nanosToWait + 999_999_999L) / 1_000_000_000L);
        log.warn("Rate limit exceeded for key={} path={} retryAfter={}s", key, path, retryAfterSeconds);

        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        String message = String.format(
                "Too many requests. Please wait %d second(s) and try again.",
                retryAfterSeconds
        );
        JwtFilter.writeJsonError(response, 429, "Too Many Requests", message, path);
    }

    private Bucket createBucket(boolean isAuthEndpoint) {
        long capacity = isAuthEndpoint ? authCapacity : bookingCapacity;
        long refillTokens = isAuthEndpoint ? authRefillTokens : bookingRefillTokens;
        long refillSeconds = isAuthEndpoint ? authRefillSeconds : bookingRefillSeconds;

        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(refillTokens, Duration.ofSeconds(refillSeconds))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String resolveBucketKey(HttpServletRequest request, String path, boolean isBookingEndpoint) {
        if (isBookingEndpoint) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
                return "booking:user:" + auth.getName().toLowerCase();
            }
        }
        return (isBookingEndpoint ? "booking:ip:" : "auth:ip:") + path + ":" + extractClientIp(request);
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
