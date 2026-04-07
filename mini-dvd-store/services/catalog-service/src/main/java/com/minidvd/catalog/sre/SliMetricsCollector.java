package com.minidvd.catalog.sre;

import io.micrometer.core.instrument.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Collects and exposes Service Level Indicators (SLIs) for Prometheus.
 * 
 * SLIs tracked:
 *   1. Availability  = successful requests / total requests
 *   2. Latency       = p50, p90, p99 response times
 *   3. Throughput     = requests per second
 *   4. Error Rate     = error requests / total requests
 *   5. Saturation     = thread pool / connection pool utilization
 */
@Component
public class SliMetricsCollector {

    private static final Logger log = LoggerFactory.getLogger(SliMetricsCollector.class);

    private final MeterRegistry registry;

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong successfulRequests = new AtomicLong(0);
    private final AtomicLong failedRequests = new AtomicLong(0);

    private final Counter sliAvailabilitySuccess;
    private final Counter sliAvailabilityTotal;
    private final Counter sliErrorsByType;

    public SliMetricsCollector(MeterRegistry registry) {
        this.registry = registry;

        // ── Availability SLI ──
        this.sliAvailabilitySuccess = Counter.builder("sli.availability.success")
                .description("Successful requests (non-5xx)")
                .register(registry);

        this.sliAvailabilityTotal = Counter.builder("sli.availability.total")
                .description("Total requests for availability calculation")
                .register(registry);

        this.sliErrorsByType = Counter.builder("sli.errors")
                .description("Errors by category")
                .tag("type", "unknown")
                .register(registry);

        // ── Gauge: current availability percentage ──
        Gauge.builder("sli.availability.percentage", this, collector -> {
            long total = collector.totalRequests.get();
            if (total == 0) return 100.0;
            return (collector.successfulRequests.get() * 100.0) / total;
        }).description("Current availability percentage")
          .register(registry);

        // ── Gauge: current error rate ──
        Gauge.builder("sli.error_rate.percentage", this, collector -> {
            long total = collector.totalRequests.get();
            if (total == 0) return 0.0;
            return (collector.failedRequests.get() * 100.0) / total;
        }).description("Current error rate percentage")
          .register(registry);
    }

    public void recordSuccess(String endpoint, long durationMs) {
        totalRequests.incrementAndGet();
        successfulRequests.incrementAndGet();
        sliAvailabilitySuccess.increment();
        sliAvailabilityTotal.increment();

        // Record latency distribution
        Timer.builder("sli.latency")
                .tag("endpoint", endpoint)
                .tag("result", "success")
                .register(registry)
                .record(java.time.Duration.ofMillis(durationMs));
    }

    public void recordFailure(String endpoint, long durationMs, String errorType) {
        totalRequests.incrementAndGet();
        failedRequests.incrementAndGet();
        sliAvailabilityTotal.increment();

        Counter.builder("sli.errors")
                .tag("type", errorType)
                .tag("endpoint", endpoint)
                .register(registry)
                .increment();

        Timer.builder("sli.latency")
                .tag("endpoint", endpoint)
                .tag("result", "failure")
                .register(registry)
                .record(java.time.Duration.ofMillis(durationMs));
    }

    @Scheduled(fixedRate = 60_000) // Every minute
    public void logSliSummary() {
        long total = totalRequests.get();
        long success = successfulRequests.get();
        double availability = total > 0 ? (success * 100.0) / total : 100.0;

        log.info("SLI Summary — total={}, success={}, failed={}, availability={:.3f}%",
                total, success, failedRequests.get(), availability);
    }
}