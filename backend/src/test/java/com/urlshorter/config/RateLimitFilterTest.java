package com.urlshorter.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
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
}
