package com.urlshorter.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Assigns a correlation request ID for structured log tracing and logs HTTP audit timing.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RequestIdFilter extends OncePerRequestFilter {

    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("AUDIT");

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        long startNs = System.nanoTime();
        String incoming = request.getHeader(REQUEST_ID_HEADER);
        String requestId = (incoming != null && !incoming.isBlank() && incoming.length() <= 64)
                ? incoming.trim()
                : UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        MDC.put(MDC_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNs) / 1_000_000L;
            AUDIT_LOG.info("event=HTTP_ACCESS method={} path={} status={} durationMs={} ip={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(),
                    durationMs, request.getRemoteAddr());
            MDC.remove(MDC_KEY);
        }
    }
}
