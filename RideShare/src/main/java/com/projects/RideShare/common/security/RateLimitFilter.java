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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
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
    private final boolean trustProxy;
    private final int trustedProxyHops;
    private final Duration bucketTtl;
    private final int maxBuckets;
    private final Clock clock;

    // In-memory buckets with last-access timestamps so unused entries expire
    private final Map<String, BucketEntry> buckets = new ConcurrentHashMap<>();

    private record BucketEntry(Bucket bucket, Instant lastAccessed) {
    }

    @Autowired
    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.auth.capacity:10}") long authCapacity,
            @Value("${app.rate-limit.auth.refill-tokens:10}") long authRefillTokens,
            @Value("${app.rate-limit.auth.refill-seconds:60}") long authRefillSeconds,
            @Value("${app.rate-limit.booking.capacity:20}") long bookingCapacity,
            @Value("${app.rate-limit.booking.refill-tokens:20}") long bookingRefillTokens,
            @Value("${app.rate-limit.booking.refill-seconds:60}") long bookingRefillSeconds,
            @Value("${app.rate-limit.trust-proxy:false}") boolean trustProxy,
            @Value("${app.rate-limit.trusted-proxy-hops:1}") int trustedProxyHops,
            @Value("${app.rate-limit.bucket-ttl-seconds:300}") long bucketTtlSeconds,
            @Value("${app.rate-limit.max-buckets:10000}") int maxBuckets) {
        this(
                enabled,
                authCapacity,
                authRefillTokens,
                authRefillSeconds,
                bookingCapacity,
                bookingRefillTokens,
                bookingRefillSeconds,
                trustProxy,
                trustedProxyHops,
                bucketTtlSeconds,
                maxBuckets,
                Clock.systemUTC()
        );
    }

    RateLimitFilter(
            boolean enabled,
            long authCapacity,
            long authRefillTokens,
            long authRefillSeconds,
            long bookingCapacity,
            long bookingRefillTokens,
            long bookingRefillSeconds,
            boolean trustProxy,
            int trustedProxyHops,
            long bucketTtlSeconds,
            int maxBuckets,
            Clock clock) {
        this.enabled = enabled;
        this.authCapacity = authCapacity;
        this.authRefillTokens = authRefillTokens;
        this.authRefillSeconds = authRefillSeconds;
        this.bookingCapacity = bookingCapacity;
        this.bookingRefillTokens = bookingRefillTokens;
        this.bookingRefillSeconds = bookingRefillSeconds;
        this.trustProxy = trustProxy;
        this.trustedProxyHops = Math.max(1, trustedProxyHops);
        this.bucketTtl = Duration.ofSeconds(Math.max(1, bucketTtlSeconds));
        this.maxBuckets = Math.max(1, maxBuckets);
        this.clock = clock;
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
        Bucket bucket = getOrCreateBucket(key, isAuthEndpoint);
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

    private Bucket getOrCreateBucket(String key, boolean isAuthEndpoint) {
        Instant now = Instant.now(clock);
        BucketEntry existing = buckets.get(key);
        if (existing != null && !isExpired(existing, now)) {
            buckets.put(key, new BucketEntry(existing.bucket(), now));
            return existing.bucket();
        }

        // Remove expired entries before adding a new bucket so memory stays bounded
        evictExpired(now);
        enforceMaxSize();

        BucketEntry created = buckets.compute(key, (k, current) -> {
            if (current != null && !isExpired(current, now)) {
                return new BucketEntry(current.bucket(), now);
            }
            return new BucketEntry(createBucket(isAuthEndpoint), now);
        });
        return created.bucket();
    }

    private void evictExpired(Instant now) {
        buckets.entrySet().removeIf(entry -> isExpired(entry.getValue(), now));
    }

    private void enforceMaxSize() {
        while (buckets.size() >= maxBuckets) {
            buckets.entrySet().stream()
                    .min(Comparator.comparing(e -> e.getValue().lastAccessed()))
                    .map(Map.Entry::getKey)
                    .ifPresent(buckets::remove);
        }
    }

    private boolean isExpired(BucketEntry entry, Instant now) {
        return !entry.lastAccessed().plus(bucketTtl).isAfter(now);
    }

    int getBucketCount() {
        return buckets.size();
    }

    void cleanupExpiredBuckets() {
        evictExpired(Instant.now(clock));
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
        String remoteAddr = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        if (!trustProxy) {
            // Direct connections must never trust client-supplied X-Forwarded-For headers
            return remoteAddr;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddr;
        }

        // Count trusted proxy hops from the RIGHT so client-prepended fake IPs are ignored
        List<String> hops = Arrays.stream(forwardedFor.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
        if (hops.size() < trustedProxyHops) {
            return remoteAddr;
        }
        return hops.get(hops.size() - trustedProxyHops);
    }
}
