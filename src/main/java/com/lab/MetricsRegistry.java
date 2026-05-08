package com.lab;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class MetricsRegistry {
    private final MeterRegistry registry;
    private final Counter requestsTotal;
    private final Counter requestsFailed;
    private final Timer requestDuration;
    private final AtomicInteger circuitBreakerState; // 0=CLOSED, 1=OPEN, 2=HALF_OPEN

    public MetricsRegistry(MeterRegistry registry) {
        this.registry = registry;
        this.requestsTotal = Counter.builder("app.requests.total")
                .description("Total de solicitudes recibidas")
                .tag("service", "payment")
                .register(registry);
        this.requestsFailed = Counter.builder("app.requests.failed")
                .description("Solicitudes fallidas")
                .tag("service", "payment")
                .register(registry);
        this.requestDuration = Timer.builder("app.request.duration")
                .description("Duración de solicitudes")
                .publishPercentiles(0.5, 0.90, 0.95, 0.99)
                .register(registry);
        this.circuitBreakerState = registry.gauge(
                "app.circuit_breaker.state",
                new AtomicInteger(0)); // 0 = CLOSED (saludable)
    }

    public void recordSuccess(long durationMs) {
        requestsTotal.increment();
        requestDuration.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void recordFailure(long durationMs) {
        requestsTotal.increment();
        requestsFailed.increment();
        requestDuration.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void setCircuitBreakerState(int state) {
        circuitBreakerState.set(state);
    }

    public double getErrorRate() {
        double total = requestsTotal.count();
        return total == 0 ? 0 : requestsFailed.count() / total;
    }
}
