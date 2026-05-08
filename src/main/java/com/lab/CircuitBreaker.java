package com.lab;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CircuitBreaker<T> {
    public enum State { CLOSED, OPEN, HALF_OPEN }

    private static final Logger log = LoggerFactory.getLogger(CircuitBreaker.class);

    private final int failureThreshold;
    private final int successThreshold;
    private final long resetTimeoutMs;

    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger failures = new AtomicInteger(0);
    private final AtomicInteger halfOpenOks = new AtomicInteger(0);
    private volatile long openedAt = 0;
    private final MetricsRegistry metrics;

    public CircuitBreaker(int failureThreshold, int successThreshold, long resetTimeoutMs, MetricsRegistry metrics) {
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.resetTimeoutMs = resetTimeoutMs;
        this.metrics = metrics;
    }

    public State getState() {
        return state.get();
    }

    public T execute(Supplier<T> operation) {
        State current = evaluateState();
        if (current == State.OPEN) {
            throw new CircuitOpenException("Circuit breaker OPEN — fast fail");
        }
        try {
            T result = operation.get();
            onSuccess();
            return result;
        } catch (Exception e) {
            onFailure();
            throw e;
        }
    }

    private State evaluateState() {
        if (state.get() == State.OPEN) {
            if (System.currentTimeMillis() - openedAt >= resetTimeoutMs) {
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    halfOpenOks.set(0);
                    metrics.setCircuitBreakerState(2);
                    log.info("Circuit breaker → HALF_OPEN");
                }
            }
        }
        return state.get();
    }

    private void onSuccess() {
        if (state.get() == State.HALF_OPEN) {
            if (halfOpenOks.incrementAndGet() >= successThreshold) {
                state.set(State.CLOSED);
                failures.set(0);
                metrics.setCircuitBreakerState(0);
                log.info("Circuit breaker → CLOSED (recuperado)");
            }
        } else {
            failures.set(0);
        }
    }

    private void onFailure() {
        if (failures.incrementAndGet() >= failureThreshold) {
            if (state.compareAndSet(State.CLOSED, State.OPEN) ||
                state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                openedAt = System.currentTimeMillis();
                metrics.setCircuitBreakerState(1);
                log.warn("Circuit breaker → OPEN ({} fallos)", failures.get());
            }
        }
    }
}
