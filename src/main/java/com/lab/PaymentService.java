package com.lab;

public class PaymentService {
    private final CircuitBreaker<PaymentResult> cb;
    private final TokenBucketRateLimiter rateLimiter;
    private final ObservableOperation observable;
    private final ExternalPaymentGateway gateway;

    public PaymentService(CircuitBreaker<PaymentResult> cb, TokenBucketRateLimiter rateLimiter,
                          ObservableOperation observable, ExternalPaymentGateway gateway) {
        this.cb = cb;
        this.rateLimiter = rateLimiter;
        this.observable = observable;
        this.gateway = gateway;
    }

    public PaymentResult processPayment(PaymentRequest req) {
        if (!rateLimiter.tryAcquire()) {
            throw new RateLimitException("Límite de solicitudes alcanzado");
        }
        return observable.execute("processPayment", () ->
                cb.execute(() -> gateway.charge(req))
        );
    }
}
