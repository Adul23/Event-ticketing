# booking-service

Bookings, two-step payment (stub by default) and the booking side of the saga.

## Run locally

```bash
# PostgreSQL: database booking_db, user booking_user (see application-dev.yml)
export DB_PASSWORD=... JWT_SECRET=... APP_CARD_HMAC_KEY=...   # JWT_SECRET: the same one identity-service signs with
./mvnw -pl booking-service -am spring-boot:run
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
