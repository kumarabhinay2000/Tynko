package com.urlshorter.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

class RateLimitFilterTest {

    @Test
    void enforcesPerIpBucketAndReturns429WithRetryAfter() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(true, 2, 2, 10, new ObjectMapper());
        FilterChain passThrough = (req, res) -> {};

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/ai/ask");
            req.setRemoteAddr("10.0.0.99");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, passThrough);
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/ai/ask");
        blockedReq.setRemoteAddr("10.0.0.99");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, passThrough);

        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isNotBlank();
        assertThat(blockedRes.getContentAsString()).contains("Rate limit exceeded");
    }

    @Test
    void doesNotBypassRateLimitWhenCallerSpoofsXForwardedForHeader() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(true, 1, 1, 10, new ObjectMapper());
        FilterChain passThrough = (req, res) -> {};

        MockHttpServletRequest first = new MockHttpServletRequest("POST", "/api/ai/ask");
        first.setRemoteAddr("10.0.0.50");
        first.addHeader("X-Forwarded-For", "198.51.100.1");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(first, firstRes, passThrough);
        assertThat(firstRes.getStatus()).isEqualTo(200);

        MockHttpServletRequest spoofedSecond = new MockHttpServletRequest("POST", "/api/ai/ask");
        spoofedSecond.setRemoteAddr("10.0.0.50");
        spoofedSecond.addHeader("X-Forwarded-For", "203.0.113.99");
        MockHttpServletResponse secondRes = new MockHttpServletResponse();
        filter.doFilter(spoofedSecond, secondRes, passThrough);
        assertThat(secondRes.getStatus()).isEqualTo(429);
    }

    @Test
    void protectsAuthEndpointsFromBruteForceWhileLeavingLogoutExempt() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(true, 10, 10, 10, 2, new ObjectMapper());
        FilterChain passThrough = (req, res) -> {};

        for (String path : List.of("/api/auth/login", "/api/auth/forgot-password")) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
            req.setRemoteAddr("10.0.0.77");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, passThrough);
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedAuth = new MockHttpServletRequest("POST", "/api/auth/register/request-otp");
        blockedAuth.setRemoteAddr("10.0.0.77");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedAuth, blockedRes, passThrough);
        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getContentAsString()).contains("auth requests");

        MockHttpServletRequest logoutReq = new MockHttpServletRequest("POST", "/api/auth/logout");
        logoutReq.setRemoteAddr("10.0.0.77");
        MockHttpServletResponse logoutRes = new MockHttpServletResponse();
        filter.doFilter(logoutReq, logoutRes, passThrough);
        assertThat(logoutRes.getStatus()).isEqualTo(200);
    }

    @Test
    @SuppressWarnings("unchecked")
    void usesRedisDistributedWindowAndFallsBackGracefullyOnRedisError() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        when(redisTemplate.execute(any(), anyList(), any()))
                .thenReturn(List.of(1L, 58L))
                .thenReturn(List.of(3L, 42L))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        RateLimitFilter filter = new RateLimitFilter(
                true, 10, 10, 10, 2, new ObjectMapper(), null, redisTemplate, true);
        FilterChain passThrough = (req, res) -> {};

        MockHttpServletRequest firstReq = new MockHttpServletRequest("POST", "/api/auth/login");
        firstReq.setRemoteAddr("10.0.0.88");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(firstReq, firstRes, passThrough);
        assertThat(firstRes.getStatus()).isEqualTo(200);
        assertThat(firstRes.getHeader("X-RateLimit-Remaining")).isEqualTo("1");

        MockHttpServletRequest secondReq = new MockHttpServletRequest("POST", "/api/auth/login");
        secondReq.setRemoteAddr("10.0.0.88");
        MockHttpServletResponse secondRes = new MockHttpServletResponse();
        filter.doFilter(secondReq, secondRes, passThrough);
        assertThat(secondRes.getStatus()).isEqualTo(429);
        assertThat(secondRes.getHeader("Retry-After")).isEqualTo("42");

        MockHttpServletRequest fallbackReq = new MockHttpServletRequest("POST", "/api/auth/login");
        fallbackReq.setRemoteAddr("10.0.0.88");
        MockHttpServletResponse fallbackRes = new MockHttpServletResponse();
        filter.doFilter(fallbackReq, fallbackRes, passThrough);
        assertThat(fallbackRes.getStatus()).isEqualTo(200);
    }
}
