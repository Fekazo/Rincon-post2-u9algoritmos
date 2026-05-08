package com.lab;

import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

public class ObservableOperation {
    private static final Logger log = LoggerFactory.getLogger(ObservableOperation.class);
    private final MetricsRegistry metrics;

    public ObservableOperation(MetricsRegistry metrics) {
        this.metrics = metrics;
    }

    public <T> T execute(String operationName, Supplier<T> operation) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        MDC.put("requestId", requestId);
        MDC.put("operation", operationName);
        long start = System.currentTimeMillis();
        try {
            log.info("Iniciando operación");
            T result = operation.get();
            long elapsed = System.currentTimeMillis() - start;
            metrics.recordSuccess(elapsed);
            log.info("Operación completada en {}ms", elapsed);
            return result;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            metrics.recordFailure(elapsed);
            log.error("Operación fallida en {}ms: {}", elapsed, e.getMessage());
            throw e;
        } finally {
            MDC.clear();
        }
    }
}
