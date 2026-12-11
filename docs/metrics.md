# Observability: health, metrics, logs

Owner: Расул (role D). Every service follows the same three rules.

## 1. Health probes (Actuator)

| Endpoint | Meaning | Used by |
| --- | --- | --- |
| `/actuator/health/liveness` | the JVM is alive | Compose `healthcheck` |
| `/actuator/health/readiness` | ready for traffic, includes the database (`readinessState, db`) | Compose `depends_on: condition: service_healthy` |

Setup in each service (`application.yml`):

```yaml
management:
  endpoints.web.exposure.include: health, info, prometheus, metrics
  endpoint.health:
    probes.enabled: true
    group.readiness.include: readinessState, db
  metrics.tags.application: ${spring.application.name}
```

These URLs are `permitAll()` in the security config. Only the Compose network can reach them, because the gateway does not route `/actuator/**`.

## 2. Business metrics (Micrometer → Prometheus)

Dependencies: `spring-boot-starter-actuator` and `micrometer-registry-prometheus`. Prometheus config: [`infra/prometheus.yml`](../infra/prometheus.yml).

| Metric in Prometheus | Service | Owner | Meaning |
| --- | --- | --- | --- |
| `bookings_created_total` | booking | Әділ | bookings accepted (`POST /bookings` → 202) |
| `bookings_cancelled_total` | booking | Әділ | bookings cancelled (payment declined or by the customer) |
| `notifications_sent_total{type}` | notification | Расул | notifications delivered, by type |
| `notifications_failed_total{type}` | notification | Расул | notifications that ended `FAILED` after 3 attempts |

A Micrometer counter `notifications.sent` is exported as `notifications_sent_total`.

Demo queries at `http://localhost:9090`:

```
sum by (type) (notifications_sent_total)
increase(notifications_failed_total[5m])
bookings_created_total - bookings_cancelled_total
```

## 3. Logs with a correlation id

- The gateway sets `X-Correlation-Id` on every request.
- `CorrelationIdFilter` puts it into the MDC and returns it in the response. If the header is missing, the filter generates one. The filter lives in notification-service for now and moves to `common`.
- In Kafka consumers there is no HTTP request. The id comes from the `X-Correlation-Id` record header if the producer sent one, otherwise it is `booking-<bookingId>`.
- One log format in every service:

```yaml
logging:
  pattern:
    level: "%5p [${spring.application.name},%X{correlationId:-}]"
```

To trace one purchase across services, take the id from the response header and search the Compose logs for it:

```bash
docker compose logs | grep <correlation-id>
```
