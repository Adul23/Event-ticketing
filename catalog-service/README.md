# catalog-service

Events and seats. Public catalog REST API and the seat side of the booking saga.
Port 8082 in the `dev` profile. Swagger UI: http://localhost:8082/swagger-ui.html

## Run locally

```bash
# PostgreSQL: database catalog_db, user catalog_user; Kafka on localhost:29092
export CATALOG_DB_PASSWORD=... JWT_SECRET=...   # JWT_SECRET: the same one identity-service signs with
./mvnw -pl catalog-service -am spring-boot:run
```

Tests: `./mvnw -pl catalog-service -am test` (unit + MockMvc).
`./mvnw -pl catalog-service -am verify` also runs `CatalogSagaIT` (Testcontainers, Docker required).

## REST

| Method | Path | Who |
|---|---|---|
| GET | `/api/v1/events?status=&from=&to=&q=&page=&size=` | anyone (status defaults to `ON_SALE`; `DRAFT` only for ORGANIZER (own) / ADMIN) |
| GET | `/api/v1/events/{id}` | anyone (a DRAFT is 404 except for its organizer / ADMIN) |
| POST | `/api/v1/events` | ORGANIZER, ADMIN. Created as `DRAFT` |
| PATCH | `/api/v1/events/{id}/status` `{"status":"ON_SALE"}` | the event's organizer, ADMIN |

Event status: `DRAFT -> ON_SALE <-> CLOSED`. `onSale` = `ON_SALE` and the event has not started.
Errors are RFC 7807 ProblemDetail (shared handler from `common`).

### GET /api/v1/events/{id}: the contract for booking-service's CatalogClient

```json
{
  "id": 1,
  "title": "KBTU Winter Gala Concert",
  "description": "Symphony orchestra and student choir",
  "venue": "KBTU Main Hall, Almaty",
  "startsAt": "2027-03-15T14:00:00Z",
  "status": "ON_SALE",
  "onSale": true,
  "currency": "KZT",
  "organizerId": "organizer-demo-id",
  "seats": [
    { "id": 1, "label": "A-1", "price": { "amount": 15000.00, "currency": "KZT" }, "status": "SOLD" }
  ]
}
```

`price` has the same shape as booking's `Money`, so `CatalogEvent(Long id, Instant startsAt, boolean onSale,
List<Seat(Long id, String label, Money price)>)` reads it as is. No token needed.

## Kafka

| Topic | Direction | Messages |
|---|---|---|
| `bookings.events` | consumed, group `catalog-service` | `BookingRequested`, `BookingConfirmed`, `BookingCancelled` (others ignored) |
| `seats.events` | produced through the outbox | `SeatsHeld`, `SeatsRejected` |
| `*.DLT` | after 2 retries (invalid messages at once) | |

Records and topic names: `common/src/main/java/kz/kbtu/ticketing/common/events`.
Key = `bookingId`. Header `__TypeId__` = class name, read by its simple name.

- `BookingRequested`: lock the seats (`FOR UPDATE`, id order), hold all or none.
  Unknown event / seat, or a seat of another event -> `SeatsRejected(NOT_FOUND)`;
  seat HELD/SOLD or event not on sale -> `SeatsRejected(NOT_AVAILABLE)`; otherwise `SeatsHeld`.
- `BookingConfirmed`: the booking's HELD seats -> SOLD.
- `BookingCancelled`: `PAYMENT_DECLINED` / `CUSTOMER_CANCELLED` -> the booking's seats (HELD or SOLD) -> AVAILABLE;
  `SEATS_REJECTED` -> nothing.

Idempotent by `messageId` (`processed_events`). The answer is written to `outbox_messages` in the same
transaction as the seat change and sent by `OutboxRelay` (at-least-once), so a crash never loses it.

## Demo data (V4)

Events 1, 2 ON_SALE, 3 DRAFT, all owned by `organizer-demo-id` (identity seed).
Seats 1, 2 of event 1 are SOLD to booking `6f1c2a7e-0000-4000-8000-000000000001` (booking seed); seat 3 is free.
