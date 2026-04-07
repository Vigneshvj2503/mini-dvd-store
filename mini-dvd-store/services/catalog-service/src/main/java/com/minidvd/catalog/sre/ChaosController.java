package com.minidvd.catalog.sre;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Chaos engineering hooks for testing resilience.
 * Only active when sre.chaos.enabled=true.
 * 
 * Inject: latency, failures, memory pressure, CPU burn
 */
@RestController
@RequestMapping("/sre/chaos")
public class ChaosController {

    private static final Logger log = LoggerFactory.getLogger(ChaosController.class);

    @Value("${sre.chaos.enabled:false}")
    private boolean chaosEnabled;

    private volatile int latencyInjectionMs = 0;
    private volatile int failureRatePercent = 0;

    @PostMapping("/latency")
    public ResponseEntity<Map<String, Object>> injectLatency(@RequestParam int ms) {
        if (!chaosEnabled) return forbidden();
        this.latencyInjectionMs = ms;
        log.warn("🔥 CHAOS: Latency injection set to {}ms", ms);
        return ResponseEntity.ok(Map.of("latencyInjectionMs", ms, "status", "active"));
    }

    @PostMapping("/failure")
    public ResponseEntity<Map<String, Object>> injectFailures(@RequestParam int percent) {
        if (!chaosEnabled) return forbidden();
        this.failureRatePercent = Math.min(percent, 100);
        log.warn("🔥 CHAOS: Failure injection set to {}%", failureRatePercent);
        return ResponseEntity.ok(Map.of("failureRatePercent", failureRatePercent, "status", "active"));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, Object>> disableChaos() {
        this.latencyInjectionMs = 0;
        this.failureRatePercent = 0;
        log.info("Chaos experiments disabled");
        return ResponseEntity.ok(Map.of("status", "all_chaos_disabled"));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(Map.of(
                "enabled", chaosEnabled,
                "latencyInjectionMs", latencyInjectionMs,
                "failureRatePercent", failureRatePercent
        ));
    }

    /**
     * Called by service layer to apply chaos effects.
     */
    public void maybeApplyChaos() throws Exception {
        if (!chaosEnabled) return;

        if (latencyInjectionMs > 0) {
            Thread.sleep(latencyInjectionMs);
        }

        if (failureRatePercent > 0 && ThreadLocalRandom.current().nextInt(100) < failureRatePercent) {
            throw new RuntimeException("Chaos-injected failure");
        }
    }

    private ResponseEntity<Map<String, Object>> forbidden() {
        return ResponseEntity.status(403)
                .body(Map.of("error", "Chaos engineering is disabled. Set sre.chaos.enabled=true"));
    }
}