package com.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {

    private CircuitBreaker<PaymentResult> cb;
    private TokenBucketRateLimiter rateLimiter;
    private ObservableOperation observable;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        MetricsRegistry metrics = new MetricsRegistry(new SimpleMeterRegistry());
        cb = new CircuitBreaker<>(3, 2, 1000, metrics);
        rateLimiter = new TokenBucketRateLimiter(100);
        observable = new ObservableOperation(metrics);
    }

    @Test
    void integrationTest() {
        StubGateway flakyGateway = new StubGateway(
                List.of(
                        new RuntimeException("timeout"),
                        new RuntimeException("timeout"),
                        new RuntimeException("timeout"),
                        PaymentResult.success("txn-001")
                )
        );
        service = new PaymentService(cb, rateLimiter, observable, flakyGateway);

        PaymentRequest req = new PaymentRequest(99.99, "USD");

        assertThrows(RuntimeException.class, () -> service.processPayment(req));
        assertThrows(RuntimeException.class, () -> service.processPayment(req));
        assertThrows(RuntimeException.class, () -> service.processPayment(req));
        assertThrows(CircuitOpenException.class, () -> service.processPayment(req));
    }

    @Test
    void circuitBreakerIsThreadSafe() throws InterruptedException {
        int threads = 20;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(threads);
        AtomicInteger opens  = new AtomicInteger(0);
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    cb.execute(() -> { throw new RuntimeException("fail"); });
                } catch (CircuitOpenException e) {
                    opens.incrementAndGet();
                } catch (Exception ignored) {}
                finally { done.countDown(); }
            }).start();
        }
        start.countDown();
        done.await(5, TimeUnit.SECONDS);
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    private static class StubGateway extends ExternalPaymentGateway {
        private final Iterator<Object> responses;

        StubGateway(List<Object> responses) {
            this.responses = responses.iterator();
        }

        @Override
        public PaymentResult charge(PaymentRequest req) {
            Object next = responses.next();
            if (next instanceof RuntimeException ex) {
                throw ex;
            }
            return (PaymentResult) next;
        }
    }
}
