package com.lab;

public class ExternalPaymentGateway {
    public PaymentResult charge(PaymentRequest req) {
        return PaymentResult.success("txn-" + req.getAmount());
    }
}
