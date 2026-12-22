package com.projects.RideShare.common.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authEndpointReturns429WithRetryAfterWhenLimitExceeded() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(true, 2, 2, 60, 5, 5, 60);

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
        RateLimitFilter filter = new RateLimitFilter(true, 5, 5, 60, 1, 1, 60);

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
        RateLimitFilter filter = new RateLimitFilter(true, 1, 1, 60, 1, 1, 60);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/rides");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        RateLimitFilter disabledFilter = new RateLimitFilter(false, 1, 1, 60, 1, 1, 60);
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/auth/login");
            MockHttpServletResponse res = new MockHttpServletResponse();
            disabledFilter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }
    }
}
