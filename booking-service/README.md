# booking-service

Bookings, two-step payment (stub by default) and the booking side of the saga.

## Run locally

```bash
# PostgreSQL localhost:5432 (booking_db / booking_user), Kafka localhost:9092, catalog on :8082
export BOOKING_DB_PASSWORD=... JWT_SECRET=... APP_CARD_HMAC_KEY=...   # JWT_SECRET: the same one identity-service signs with
./mvnw -pl booking-service -am spring-boot:run -Dspring-boot.run.profiles=dev   # listens on :8083
```

Tests: `./mvnw -pl booking-service -am test`.

## Access

| Method | Path | Who |
|---|---|---|
| POST | `/api/v1/bookings` | CUSTOMER (buyer = token `sub`) |
| GET | `/api/v1/bookings?status=&eventId=&page=&size=` | any logged-in user, own bookings only |
| GET | `/api/v1/bookings/{id}` | owner, ADMIN |
| GET | `/api/v1/bookings/{id}/payment` | owner, ADMIN |
| POST | `/api/v1/bookings/{id}/cancel` | owner |
| GET | `/api/v1/bookings/admin?buyerId=&status=&eventId=` | ADMIN |

No token or a bad token: 401. Not the owner: **403**, because ownership is checked by `@PreAuthorize` before the method runs (week 12) and booking ids are random UUIDs, so a 403 tells nothing that could be guessed; an id that does not exist is still 404.

## Catalog client

`CatalogGateway` calls catalog-service `GET /api/v1/events/{id}` (`app.catalog.base-url`; docker: `http://catalog-service:8080`)
with a 1 s connect and 2 s read timeout, `@Retry` (3 attempts) around `@CircuitBreaker`. When catalog is down and the
breaker is open, the last snapshot (Caffeine, 10 min) is used; with no snapshot the API answers **503** with `Retry-After: 10`.

## Kafka

| Topic | Direction | Events (common `kz.kbtu.ticketing.common.events`) |
|---|---|---|
| `bookings.events` | produce, key = bookingId, after commit | BookingRequested, BookingConfirmed, BookingCancelled |
| `seats.events` | consume, group `booking-service` | SeatsHeld, SeatsRejected |
| `seats.events.DLT` | dead letters | after 1 try + 2 retries 1 s apart, or a bad payload at once |

Each consumed event is recorded in `processed_events`, so a redelivered message changes nothing.
