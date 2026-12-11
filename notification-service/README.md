# notification-service

Owner: Расул (role D). The service tells buyers about their bookings. It reads `bookings.events` in its own consumer group `notification-service`, stores notifications in `notification_db`, and sends them with a `@Scheduled` dispatcher.

## What it does

| Kafka event | Result |
| --- | --- |
| `BookingConfirmed` | `BOOKING_CONFIRMED` is sent right away. A `REMINDER` is scheduled for `startsAt - 24 h`, but only if that moment is still in the future. |
| `BookingCancelled` | The pending `REMINDER` is cancelled, and a `BOOKING_CANCELLED` with the reason is sent. |
| any other type | Ignored. |
| broken or invalid message | Goes to `bookings.events.DLT` without retries. |

Domain rules, covered by unit tests in `NotificationTest`:

- At most 3 automatic send attempts, then the notification is `FAILED`. Each failed attempt pushes the next one back by 30 s × the attempt number.
- An ADMIN retry gives exactly one more attempt.
- A reminder of a cancelled booking never goes out.

## API `/api/v1/notifications`

| Method | Path | Who |
| --- | --- | --- |
| GET | `/` (`?type=&status=&page=&size=`) | any user, own notifications only |
| GET | `/{id}` (with send attempts) | owner or ADMIN |
| PATCH | `/{id}/read` | owner |
| GET | `/admin` (`?recipientId=&bookingId=&type=&status=&page=`) | ADMIN |
| POST | `/{id}/retry` | ADMIN, only a `FAILED` notification |
| GET | `/stats` | ADMIN |

Swagger UI: `http://localhost:8084/swagger-ui.html` (dev profile).

## Configuration

| Env var | Meaning |
| --- | --- |
| `JWT_SECRET` | HS256 key shared with identity, at least 32 bytes. Required, no default. |
| `NOTIFICATION_DB_PASSWORD` | password of `notification_user` (dev profile) |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | database in Docker |
| `APP_NOTIFICATION_SENDER` | `log` (default) or `smtp`. `smtp` also needs `SPRING_MAIL_HOST`. |

Demo of the failure path: a recipient e-mail ending in `@fail.test` always fails. You then see 3 attempts, the status `FAILED`, and `notifications_failed_total` going up.

## Run

Tests need a running Docker, because the `*IT` classes use Testcontainers:

```bash
sh mvnw -f notification-service/pom.xml verify
```

The coverage report is written to `notification-service/target/site/jacoco/index.html`.

To build the Docker image from the repository root:

```bash
docker build -f notification-service/Dockerfile -t notification-service .
```

## Temporary until `common` exists

These pieces are marked "MOVES TO COMMON" or "TEMPORARY" in the code:

- the parent POM
- `events/*` (event records, `Topics`)
- `SecurityConfig`
- `NotificationExceptionHandler`
- `CorrelationIdFilter`
- `AbstractIntegrationTest` (goes into the common test-jar)
- the JaCoCo plugin (goes into the parent POM)
