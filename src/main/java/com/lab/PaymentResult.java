package com.lab;

public class PaymentResult {
    private final boolean success;
    private final String transactionId;
    private final String error;

    private PaymentResult(boolean success, String transactionId, String error) {
        this.success = success;
        this.transactionId = transactionId;
        this.error = error;
    }

    public static PaymentResult success(String transactionId) {
        return new PaymentResult(true, transactionId, null);
    }

    public static PaymentResult failure(String error) {
        return new PaymentResult(false, null, error);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getError() {
        return error;
    }
}
