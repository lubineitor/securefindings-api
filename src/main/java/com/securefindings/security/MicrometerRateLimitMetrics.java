package com.securefindings.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Component
final class MicrometerRateLimitMetrics implements RateLimitMetrics {

    private static final String METRIC_NAME = "securefindings.rate_limit.requests";

    private final MeterRegistry meterRegistry;
    private final ConcurrentMap<MeterKey, Counter> counters = new ConcurrentHashMap<>();

    MicrometerRateLimitMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public void recordAllowed(String quota) {
        increment("allowed", quota);
    }

    @Override
    public void recordRateLimited(String quota) {
        increment("rate_limited", quota);
    }

    @Override
    public void recordUnavailable(String quota) {
        increment("unavailable", quota);
    }

    private void increment(
            String outcome,
            String quota) {

        MeterKey key = new MeterKey(outcome, quota);
        counters.computeIfAbsent(key, this::createCounter)
                .increment();
    }

    private Counter createCounter(MeterKey key) {

        return Counter.builder(METRIC_NAME)
                .description("Resultados del rate limiter")
                .tag("outcome", key.outcome())
                .tag("quota", key.quota())
                .register(meterRegistry);
    }

    private record MeterKey(
            String outcome,
            String quota) {
    }
}
