package com.projects.RideShare.common.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authEndpointReturns429WithRetryAfterWhenLimitExceeded() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                true, 2, 2, 60, 5, 5, 60, false, 1, 300, 1000, Clock.systemUTC()
        );

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            req.setRemoteAddr("10.0.0.1");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/auth/login");
        blockedReq.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());

        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isNotBlank();
        assertThat(Integer.parseInt(blockedRes.getHeader("Retry-After"))).isGreaterThanOrEqualTo(1);
        assertThat(blockedRes.getContentAsString()).contains("Too many requests");
    }

    @Test
    void bookingEndpointRateLimitsPerAuthenticatedUser() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                true, 5, 5, 60, 1, 1, 60, false, 1, 300, 1000, Clock.systemUTC()
        );

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice@example.com", null, List.of())
        );

        MockHttpServletRequest first = new MockHttpServletRequest("POST", "/bookings");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(first, firstRes, new MockFilterChain());
        assertThat(firstRes.getStatus()).isEqualTo(200);

        MockHttpServletRequest second = new MockHttpServletRequest("POST", "/bookings");
        MockHttpServletResponse secondRes = new MockHttpServletResponse();
        filter.doFilter(second, secondRes, new MockFilterChain());
        assertThat(secondRes.getStatus()).isEqualTo(429);

        // Different user behind same IP still has their own bucket
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob@example.com", null, List.of())
        );
        MockHttpServletRequest bobReq = new MockHttpServletRequest("POST", "/bookings");
        MockHttpServletResponse bobRes = new MockHttpServletResponse();
        filter.doFilter(bobReq, bobRes, new MockFilterChain());
        assertThat(bobRes.getStatus()).isEqualTo(200);
    }

    @Test
    void nonLimitedEndpointsAndDisabledModePassThrough() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                true, 1, 1, 60, 1, 1, 60, false, 1, 300, 1000, Clock.systemUTC()
        );

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/rides");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        RateLimitFilter disabledFilter = new RateLimitFilter(
                false, 1, 1, 60, 1, 1, 60, false, 1, 300, 1000, Clock.systemUTC()
        );
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            MockHttpServletResponse res = new MockHttpServletResponse();
            disabledFilter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void ignoresSpoofedXForwardedForWhenTrustProxyIsDisabled() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                true, 2, 2, 60, 5, 5, 60, false, 1, 300, 1000, Clock.systemUTC()
        );

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            req.setRemoteAddr("203.0.113.10");
            req.addHeader("X-Forwarded-For", "198.51.100." + i);
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        // Third request with a new spoofed X-Forwarded-For must still be blocked
        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/auth/login");
        blockedReq.setRemoteAddr("203.0.113.10");
        blockedReq.addHeader("X-Forwarded-For", "198.51.100.99");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());

        assertThat(blockedRes.getStatus()).isEqualTo(429);
    }

    @Test
    void resolvesRightmostIpBehindTrustedProxyIgnoringSpoofedLeftEntry() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(
                true, 2, 2, 60, 5, 5, 60, true, 1, 300, 1000, Clock.systemUTC()
        );

        // Attacker varies the leftmost IP, while proxy appends real client IP 203.0.113.5 on the right
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            req.setRemoteAddr("10.0.0.1");
            req.addHeader("X-Forwarded-For", "198.51.100." + i + ", 203.0.113.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/auth/login");
        blockedReq.setRemoteAddr("10.0.0.1");
        blockedReq.addHeader("X-Forwarded-For", "198.51.100.99, 203.0.113.5");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertThat(blockedRes.getStatus()).isEqualTo(429);

        // A genuinely different real client IP gets its own bucket
        MockHttpServletRequest otherClient = new MockHttpServletRequest("POST", "/auth/login");
        otherClient.setRemoteAddr("10.0.0.1");
        otherClient.addHeader("X-Forwarded-For", "203.0.113.42");
        MockHttpServletResponse otherRes = new MockHttpServletResponse();
        filter.doFilter(otherClient, otherRes, new MockFilterChain());
        assertThat(otherRes.getStatus()).isEqualTo(200);
    }

    @Test
    void supportsMultipleTrustedProxyHops() throws Exception {
        // e.g. client-spoofed, real-client-ip, cloudflare-edge-ip (trustedProxyHops = 2 -> real-client-ip)
        RateLimitFilter filter = new RateLimitFilter(
                true, 1, 1, 60, 5, 5, 60, true, 2, 300, 1000, Clock.systemUTC()
        );

        MockHttpServletRequest first = new MockHttpServletRequest("POST", "/auth/login");
        first.setRemoteAddr("10.0.0.1");
        first.addHeader("X-Forwarded-For", "1.1.1.1, 203.0.113.7, 172.64.10.2");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(first, firstRes, new MockFilterChain());
        assertThat(firstRes.getStatus()).isEqualTo(200);

        MockHttpServletRequest second = new MockHttpServletRequest("POST", "/auth/login");
        second.setRemoteAddr("10.0.0.1");
        second.addHeader("X-Forwarded-For", "9.9.9.9, 203.0.113.7, 172.64.10.99");
        MockHttpServletResponse secondRes = new MockHttpServletResponse();
        filter.doFilter(second, secondRes, new MockFilterChain());
        assertThat(secondRes.getStatus()).isEqualTo(429);
    }

    @Test
    void expiresUnusedBucketsAfterTtl() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-22T12:00:00Z"));
        RateLimitFilter filter = new RateLimitFilter(
                true, 5, 5, 60, 5, 5, 60, false, 1, 60, 1000, clock
        );

        MockHttpServletRequest req1 = new MockHttpServletRequest("POST", "/auth/login");
        req1.setRemoteAddr("203.0.113.1");
        filter.doFilter(req1, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(filter.getBucketCount()).isEqualTo(1);

        // Advance past the 60s TTL; next new client triggers cleanup of the expired entry
        clock.advance(Duration.ofSeconds(61));
        MockHttpServletRequest req2 = new MockHttpServletRequest("POST", "/auth/login");
        req2.setRemoteAddr("203.0.113.2");
        filter.doFilter(req2, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(filter.getBucketCount()).isEqualTo(1);
    }

    @Test
    void enforcesMaxBucketsCapByEvictingOldest() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-22T12:00:00Z"));
        RateLimitFilter filter = new RateLimitFilter(
                true, 5, 5, 60, 5, 5, 60, false, 1, 300, 3, clock
        );

        for (int i = 1; i <= 10; i++) {
            clock.advance(Duration.ofSeconds(1));
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            req.setRemoteAddr("203.0.113." + i);
            filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
            assertThat(filter.getBucketCount()).isLessThanOrEqualTo(3);
        }

        assertThat(filter.getBucketCount()).isEqualTo(3);
    }
}
