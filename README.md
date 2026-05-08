# Escalability — Observabilidad y Patrones de Resiliencia

## Compilación

```bash
mvn compile
```

## Ejecución de Tests

```bash
mvn test
```

## Interpretación de Resultados

### Logging estructurado (MDC)
Cada operación genera logs con `requestId` y `operation` en el formato:
```
%d [%thread] [%X{requestId}] [%X{operation}] %-5level %logger - %msg
```
Ejemplo de salida:
```
2026-05-08 15:21:40,678 [main] [43836d9a] [processPayment] ERROR c.l.ObservableOperation - Operación fallida en 2ms: timeout
```

### Métricas (Micrometer)
- `app.requests.total` — contador de solicitudes.
- `app.requests.failed` — contador de fallos.
- `app.request.duration` — temporizador con percentiles p50, p90, p95, p99.
- `app.circuit_breaker.state` — gauge: 0=CLOSED, 1=OPEN, 2=HALF_OPEN.
- `getErrorRate()` — ratio fallos/total.

### Circuit Breaker
Transiciones: `CLOSED → (N fallos) → OPEN → (timeout) → HALF_OPEN → (N éxitos) → CLOSED`. En OPEN rechaza inmediatamente con `CircuitOpenException`.

### Rate Limiter (Token Bucket)
Permite ráfagas hasta `capacity`. Tokens se rellenan a razón de `capacity/1000` por ms. `tryAcquire()` retorna `false` cuando no hay tokens suficientes.

### Test de concurrencia
20 threads lanzan fallos simultáneamente. El uso de `AtomicReference.compareAndSet` garantiza que solo un thread transicione a OPEN; los demás reciben `CircuitOpenException`.

## Análisis de Complejidad

### CircuitBreaker.execute()
- **Tiempo:** O(1) — operaciones atómicas sin iteración.
- **Espacio:** O(1) — estado fijo (contadores atómicos, referencia de estado, timestamp).

### TokenBucketRateLimiter.tryAcquire()
- **Tiempo:** O(1) — refill con aritmética constante, bloqueo `synchronized` sobre sección crítica mínima.
- **Espacio:** O(1) — tres enteros + un lock.

### ObservableOperation.execute()
- **Tiempo:** O(T) donde T es el tiempo de la operación delegada. La instrumentación agrega overhead constante (`System.currentTimeMillis()` + logging + actualización de métricas).
- **Espacio:** O(1) — entradas MDC (dos strings de longitud fija).

### PaymentService.processPayment()
- **Tiempo:** O(1) + overhead de los tres patrones en serie.
- **Espacio:** O(1).

### Complejidad general del pipeline
Cada solicitud pasa por Rate Limiter → Circuit Breaker → Observabilidad → Gateway en O(1) añadido sobre el tiempo del gateway externo. No hay estructuras de datos que crezcan con la carga; los contadores atómicos y el gauge son invariantes en memoria. El sistema es escalable horizontalmente y thread-safe por diseño.
