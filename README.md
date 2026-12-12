# Event Ticketing

Ticket sales for events, built as four Spring Boot microservices behind one gateway.
A customer browses events, books up to 6 seats, pays by card and gets a notification.
Seat booking runs as a saga over Kafka: if the payment fails, the seats are released automatically.

Course project for INFT3132 "Backend Framework. Spring" (KBTU, Fall 2026).

## Architecture

```
                         ┌──────────────────────────┐
   client ──HTTP──▶      │   gateway  :8080          │  single entry point, CORS, X-Correlation-Id
                         └──────────┬───────────────┘
            ┌──────────────┬────────┴───────┬──────────────────┐
            ▼              ▼                ▼                  ▼
     identity-service  catalog-service  booking-service  notification-service
     users, login,     events, seats,   bookings,        e-mail / log
     JWT               seat holds       payment, saga    notifications
            │              ▲   │            │  ▲               ▲
            │              │   │  REST (prices, seats)          │
            │              │   └────────────┘  │               │
            │              │                   │               │
            │         ┌────┴───────────────────┴───────────────┴────┐
            │         │ Kafka: bookings.events, seats.events (+ .DLT) │
            │         └───────────────────────────────────────────────┘
            ▼              ▼                ▼                  ▼
       identity_db     catalog_db       booking_db       notification_db   (one PostgreSQL 16)
```

| Service | Responsibility | Main entities |
| --- | --- | --- |
| `identity-service` | Registration, login, JWT issuing (HS256), roles CUSTOMER / ORGANIZER / ADMIN | `AppUser`, `UserRole` |
| `catalog-service` | Events and seats, public browsing, seat holds in the saga, transactional outbox | `Event`, `Seat` |
| `booking-service` | Bookings, two-step card payment, saga orchestration, HTTP client to Catalog | `Booking`, `BookingItem` |
| `notification-service` | Confirmation, cancellation and 24 h reminder notifications | `Notification`, `Delivery` |
| `gateway` | Spring Cloud Gateway: routing, CORS, correlation id | — |
| `common` | Shared Kafka event contracts and ProblemDetail error handler | `IntegrationEvent` and the events |

Each service owns its own database. Services talk only through REST and Kafka, never through each other's tables.

## Tech stack

Java 21 · Spring Boot 3.5 · Spring Security (OAuth2 resource server, JWT) · Spring Data JPA · Flyway ·
PostgreSQL 16 · Apache Kafka (KRaft) · Spring Cloud Gateway · Resilience4j · Caffeine · springdoc-openapi ·
Testcontainers · JaCoCo · Micrometer / Prometheus · Docker Compose · Maven (multi-module)

## Quick start

Requirements: Docker Desktop, Java 21 (only to build or test outside Docker).

```bash
cp .env.example .env          # then fill in every empty value
docker compose up --build -d
docker compose ps             # wait until every service is "healthy"
```

Generate the secrets (`JWT_SECRET`, `APP_CARD_HMAC_KEY`, all `*_DB_PASSWORD`, `POSTGRES_PASSWORD`):

```bash
openssl rand -base64 48
```

On Windows PowerShell:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

After changing a database password, recreate the volume: `docker compose down -v`.

Prometheus is optional: `docker compose --profile monitoring up -d`, then open http://localhost:9090.

### Demo users

| Email | Password | Role |
| --- | --- | --- |
| `customer@demo.test` | `Customer123!` | CUSTOMER |
| `organizer@demo.test` | `Organizer123!` | ORGANIZER |
| `admin@demo.test` | `Admin123!` | ADMIN |

These are seed data for the local demo only.

### End-to-end demo

Open `http/demo.http` in IntelliJ IDEA (or VS Code REST Client) and run the requests in order:
login → list events → book two seats (202 Accepted) → booking becomes CONFIRMED → seats are SOLD →
a BOOKING_CONFIRMED notification appears.

To see the compensation, book with the test card `4000 0000 0000 0002`: it authorizes but is declined
at capture, so the booking becomes CANCELLED (PAYMENT_DECLINED) and Catalog releases the seats.

Trace one purchase across all services:

```bash
docker compose logs | grep demo-e2e-1
```

## API

All calls go through the gateway at `http://localhost:8080`.

| Path | Service | Auth |
| --- | --- | --- |
| `POST /api/v1/auth/register`, `POST /api/v1/auth/login` | identity | public |
| `/api/v1/users/**` | identity | token; list / roles / status: ADMIN |
| `GET /api/v1/events/**` | catalog | public |
| other `/api/v1/events/**` | catalog | ORGANIZER or ADMIN |
| `/api/v1/bookings/**` | booking | CUSTOMER (own bookings), ADMIN (all) |
| `/api/v1/notifications/**` | notification | owner, ADMIN |

Each service also serves Swagger UI at `/swagger-ui.html` when run with the `dev` profile
(identity :8081, catalog :8082, booking :8083, notification :8084). Errors are returned as RFC 9457 ProblemDetail.

## The booking saga

```
booking                         Kafka                          catalog
  │ authorize card, save PENDING                                  │
  │── BookingRequested ──▶ bookings.events ──────────────────────▶│ lock seats (FOR UPDATE)
  │                                                               │ all free → HELD
  │◀──────────────────── seats.events ◀── SeatsHeld / SeatsRejected (via outbox)
  │ capture payment
  │   ok       → CONFIRMED ── BookingConfirmed ──▶ catalog: HELD → SOLD
  │   declined → CANCELLED ── BookingCancelled ──▶ catalog: seats → AVAILABLE   (compensation)
  │ seats rejected → void payment, CANCELLED (SEATS_REJECTED)
  ▼
notification-service reads bookings.events in its own consumer group and notifies the buyer.
```

Delivery guarantees:

- **Message key = `bookingId`**: all messages of one booking land in one partition and stay in order.
- **At-least-once + idempotent consumers**: every event has a `messageId`; each consumer records it in
  `processed_events` in the same transaction as its state change, so duplicates are skipped.
- **Dead letter topics**: a message that still fails after 2 retries (1 s apart) goes to `<topic>.DLT`.
  Malformed messages go there immediately.
- **Publishing**: Catalog uses a transactional outbox (`outbox_messages` + scheduled relay).
  Booking publishes with `@TransactionalEventListener(AFTER_COMMIT)`; moving it to an outbox is the next step.

Topics: `bookings.events`, `seats.events`, `bookings.events.DLT`, `seats.events.DLT` (3 partitions each).
Consumer groups: `booking-service`, `catalog-service`, `notification-service`.

## Resilience of the synchronous call

Booking calls Catalog over HTTP (Spring HTTP interface) to read the event, seats and prices:

- timeouts on connect and read;
- `@Retry` — up to 3 attempts, only on 5xx and timeouts (a 404 is an answer, not a failure);
- `@CircuitBreaker` — stops calling Catalog while it keeps failing;
- fallback — the last good snapshot from a Caffeine cache; without one, `503` with `Retry-After`.

## Security

- JWT (HS256) issued only by identity-service, valid 15 minutes; every service verifies the signature
  itself with the shared `JWT_SECRET`. The gateway passes the token through.
- Roles come from the `roles` claim; method security with `@PreAuthorize`.
- The buyer is always the token's `sub`, never a request field; owners see only their own bookings.
- Passwords: BCrypt via `DelegatingPasswordEncoder` (`{bcrypt}…`).
- Cards: the number, CVV and expiry are never stored, logged or sent to Kafka. Only the last 4 digits and
  an HMAC-SHA256 fingerprint (key `APP_CARD_HMAC_KEY`) are kept.
- Secrets live only in `.env` (git-ignored). `.env.example` has no values.

## Build and test

```bash
./mvnw clean verify                              # all modules, unit + integration tests
./mvnw -pl booking-service -am verify            # one service and what it depends on
```

Integration tests use Testcontainers (real PostgreSQL 16 and Kafka), so Docker must be running.
Coverage reports (unit + integration merged): `<module>/target/site/jacoco/index.html`.

## Docker

Every service has a multi-stage Dockerfile: build on `eclipse-temurin:21-jdk`, run on `eclipse-temurin:21-jre`,
layered jar (`-Djarmode=tools`) for fast rebuilds, non-root user, `-XX:MaxRAMPercentage=75`.
Compose starts services in dependency order with healthchecks (`depends_on: condition: service_healthy`)
and memory limits so the whole system fits on a laptop.

## Repository layout

```
common/                shared event contracts, error handler
identity-service/      each service: src/main (api, application, domain, persistence, security),
catalog-service/       Flyway migrations in src/main/resources/db/migration,
booking-service/       Dockerfile, README.md with service details
notification-service/
gateway/
infra/                 postgres init script, prometheus config
http/                  demo.http and per-service request collections
docs/                  ADRs and the metrics guide
compose.yaml
```

## Team

| Member | Role | Owns |
| --- | --- | --- |
| Ерғазы Әділ | Team lead, integration | `booking-service`, gateway, compose |
| Райымбек Бекжан | Security | `identity-service` |
| Орынбасаров Нурсултан | Platform | `catalog-service`, `common`, Maven parent |
| Расул | Quality | `notification-service`, Testcontainers, JaCoCo, metrics |
