package com.minidvd.catalog.filter;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestIdFilter.class);

    private static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String MDC_REQUEST_ID = "requestId";
    private static final String MDC_METHOD = "httpMethod";
    private static final String MDC_PATH = "httpPath";
    private static final String MDC_STATUS = "httpStatus";
    private static final String MDC_DURATION = "durationMs";
    private static final String MDC_CLIENT_IP = "clientIp";

    private final MeterRegistry meterRegistry;

    public RequestIdFilter(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // ── Extract or generate request ID ──
        String requestId = request.getHeader(REQUEST_ID_HEADER);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }

        // ── Populate MDC for structured logging ──
        MDC.put(MDC_REQUEST_ID, requestId);
        MDC.put(MDC_METHOD, request.getMethod());
        MDC.put(MDC_PATH, request.getRequestURI());
        MDC.put(MDC_CLIENT_IP, getClientIp(request));

        // ── Set response header for traceability ──
        response.setHeader(REQUEST_ID_HEADER, requestId);

        Instant start = Instant.now();
        Timer.Sample timerSample = Timer.start(meterRegistry);

        try {
            log.info("Request started: {} {}", request.getMethod(), request.getRequestURI());
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = java.time.Duration.between(start, Instant.now()).toMillis();
            MDC.put(MDC_STATUS, String.valueOf(response.getStatus()));
            MDC.put(MDC_DURATION, String.valueOf(durationMs));

            // ── Record custom latency metric ──
            timerSample.stop(Timer.builder("http.request.duration")
                    .tag("method", request.getMethod())
                    .tag("uri", normalizePath(request.getRequestURI()))
                    .tag("status", String.valueOf(response.getStatus()))
                    .description("HTTP request duration")
                    .register(meterRegistry));

            log.info("Request completed: {} {} → {} ({}ms)",
                    request.getMethod(), request.getRequestURI(),
                    response.getStatus(), durationMs);

            MDC.clear();
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : request.getRemoteAddr();
    }

    private String normalizePath(String path) {
        // Normalize /movies/DVD-1001 → /movies/{id} for low-cardinality metrics
        return path.replaceAll("/movies/[^/]+", "/movies/{id}")
                    .replaceAll("/sre/[^/]+", "/sre/{id}");
    }
}