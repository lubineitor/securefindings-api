package com.securefindings.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class MicrometerRateLimitMetricsTest {

    @Test
    void deberiaSepararContadoresPorResultadoYCuota() {
        MeterRegistry meterRegistry = new SimpleMeterRegistry();
        MicrometerRateLimitMetrics metrics = new MicrometerRateLimitMetrics(meterRegistry);

        metrics.recordAllowed("global");
        metrics.recordAllowed("global");
        metrics.recordAllowed("POST /api/v1/findings/import");
        metrics.recordRateLimited("PATCH /api/v1/findings/status/bulk");
        metrics.recordUnavailable("global");

        assertEquals(2.0, counter(meterRegistry, "allowed", "global").count(), 0.0);
        assertEquals(
                1.0,
                counter(meterRegistry, "allowed", "POST /api/v1/findings/import").count(),
                0.0);
        assertEquals(
                1.0,
                counter(
                        meterRegistry,
                        "rate_limited",
                        "PATCH /api/v1/findings/status/bulk").count(),
                0.0);
        assertEquals(1.0, counter(meterRegistry, "unavailable", "global").count(), 0.0);
        assertEquals(4, meterRegistry.getMeters().size());
    }

    private static Counter counter(
            MeterRegistry meterRegistry,
            String outcome,
            String quota) {

        return meterRegistry.get("securefindings.rate_limit.requests")
                .tag("outcome", outcome)
                .tag("quota", quota)
                .counter();
    }
}
