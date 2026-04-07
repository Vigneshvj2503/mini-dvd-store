package com.minidvd.catalog.controller;

import com.minidvd.catalog.sre.ErrorBudgetTracker;
import com.minidvd.catalog.sre.SliMetricsCollector;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/sre")
public class SreDashboardController {

    @Value("${sre.slo.availability-target}")
    private double availabilitySlo;

    @Value("${sre.slo.latency-p99-target-ms}")
    private int latencyP99Target;

    @Value("${sre.slo.latency-p50-target-ms}")
    private int latencyP50Target;

    private final ErrorBudgetTracker errorBudget;
    private final CircuitBreakerRegistry cbRegistry;

    public SreDashboardController(ErrorBudgetTracker errorBudget,
                                   CircuitBreakerRegistry cbRegistry) {
        this.errorBudget = errorBudget;
        this.cbRegistry = cbRegistry;
    }

    /**
     * GET /sre/status — Full SRE health dashboard
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSreStatus() {
        Map<String, Object> dashboard = new LinkedHashMap<>();

        // ── SLO Definitions ──
        Map<String, Object> slos = new LinkedHashMap<>();
        slos.put("availabilityTarget", availabilitySlo + "%");
        slos.put("latencyP99Target", latencyP99Target + "ms");
        slos.put("latencyP50Target", latencyP50Target + "ms");
        dashboard.put("sloDefinitions", slos);

        // ── Error Budget ──
        Map<String, Object> budget = new LinkedHashMap<>();
        budget.put("remainingPercent", round(errorBudget.getRemainingBudgetPercent()));
        budget.put("burnRate", round(errorBudget.getBurnRate()));
        budget.put("status", errorBudget.getRemainingBudgetPercent() > 20 ? "HEALTHY" : "AT_RISK");
        dashboard.put("errorBudget", budget);

        // ── Circuit Breaker States ──
        Map<String, Object> circuitBreakers = new LinkedHashMap<>();
        cbRegistry.getAllCircuitBreakers().forEach(cb -> {
            Map<String, Object> cbInfo = new LinkedHashMap<>();
            cbInfo.put("state", cb.getState().name());
            cbInfo.put("failureRate", cb.getMetrics().getFailureRate() + "%");
            cbInfo.put("bufferedCalls", cb.getMetrics().getNumberOfBufferedCalls());
            cbInfo.put("failedCalls", cb.getMetrics().getNumberOfFailedCalls());
            cbInfo.put("successCalls", cb.getMetrics().getNumberOfSuccessfulCalls());
            cbInfo.put("notPermittedCalls", cb.getMetrics().getNumberOfNotPermittedCalls());
            circuitBreakers.put(cb.getName(), cbInfo);
        });
        dashboard.put("circuitBreakers", circuitBreakers);

        dashboard.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(dashboard);
    }

    /**
     * GET /sre/error-budget — Focused error budget view
     */
    @GetMapping("/error-budget")
    public ResponseEntity<Map<String, Object>> getErrorBudget() {
        Map<String, Object> result = new LinkedHashMap<>();
        double remaining = errorBudget.getRemainingBudgetPercent();
        double burnRate = errorBudget.getBurnRate();

        result.put("slo", availabilitySlo + "%");
        result.put("errorBudgetTotal", round(100.0 - availabilitySlo) + "%");
        result.put("budgetRemaining", round(remaining) + "%");
        result.put("budgetConsumed", round(100.0 - remaining) + "%");
        result.put("burnRate", round(burnRate));
        result.put("burnRateStatus", burnRate > 1.0 ? "BURNING_FAST" : "SUSTAINABLE");
        result.put("recommendation", getRecommendation(remaining, burnRate));

        return ResponseEntity.ok(result);
    }

    private String getRecommendation(double remaining, double burnRate) {
        if (remaining < 10) return "🚨 FREEZE all non-critical deployments. Focus on reliability.";
        if (remaining < 25) return "⚠️ Reduce deployment frequency. Prioritize stability.";
        if (burnRate > 2.0) return "⚡ Burn rate too high. Investigate recent regressions.";
        if (burnRate > 1.0) return "📊 Slightly elevated burn rate. Monitor closely.";
        return "✅ Budget healthy. Safe to deploy.";
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}