# identity-service

Owner: Бекжан (role A, security lead). Users, roles and JWT: the only service that *issues*
tokens; every other service only *decodes* them.

## What it does

| Endpoint | Who | Notes |
| --- | --- | --- |
| `POST /api/v1/auth/register` | anyone | Always creates a `CUSTOMER`. An ADMIN grants `ORGANIZER`/`ADMIN` later - self-service elevation is not allowed. |
| `POST /api/v1/auth/login` | anyone | Returns a 15-minute bearer token. Wrong email, wrong password and a blocked account all return the same `401` message, so an attacker learns nothing. |
| `GET /api/v1/users/me` | any authenticated user | id comes from the JWT subject, never from a parameter. |
| `GET /api/v1/users` | ADMIN | Paged, filters: `role`, `enabled`, `email` (substring). |
| `PATCH /api/v1/users/{id}/roles` | ADMIN | Replaces the full role set. A user must keep at least one role (domain rule, unit-tested in `AppUserTest`). |
| `PATCH /api/v1/users/{id}/status` | ADMIN | Block (`enabled: false`) / unblock a user. |

Domain rule, covered by unit tests in `AppUserTest`: `AppUser.changeRoles` refuses an empty set.

## JWT

HS256, signed and verified with the same shared secret (`app.jwt.secret`, env `JWT_SECRET`,
at least 32 bytes, no default). Claims: `iss` (`identity-service`), `sub` (the user's id, **not**
the email - this is what booking's `buyerId` and notification's `recipientId` compare against),
`iat`, `exp` (+15 min), `roles` (already prefixed, e.g. `"ROLE_CUSTOMER"`).

Swagger UI: `http://localhost:8081/swagger-ui.html` (dev profile).

## Demo users (V3 seed)

| Email | Password | Role | id |
| --- | --- | --- | --- |
| `customer@demo.test` | `Customer123!` | CUSTOMER | `customer-demo-id` |
| `organizer@demo.test` | `Organizer123!` | ORGANIZER | `organizer-demo-id` |
| `admin@demo.test` | `Admin123!` | ADMIN | `admin-demo-id` |

**TO AGREE before the demo:** `customer-demo-id` is also the `buyer_id` of B's seeded bookings
(`booking-service` V3) - log in as that customer and `GET /api/v1/bookings` (through the gateway)
should show the seeded bookings. `organizer-demo-id` is meant to own C's seeded events once
catalog-service exists.

## Configuration

| Env var | Meaning |
| --- | --- |
| `JWT_SECRET` | HS256 key, at least 32 bytes. Required, no default. Shared with every other service. |
| `IDENTITY_DB_PASSWORD` | password of `identity_user` (dev profile) |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | database in Docker |
| `APP_CORS_ALLOWED_ORIGINS` | comma-separated list, used by the docker profile |

## Run

Tests need a running Docker, because `IdentityFlowIT` uses Testcontainers:

```bash
sh mvnw -f identity-service/pom.xml verify
```

The coverage report is written to `identity-service/target/site/jacoco/index.html`.

To build the Docker image from the repository root:

```bash
docker build -f identity-service/Dockerfile -t identity-service .
```

## Temporary until `common` exists

These pieces are marked "TEMPORARY" in the code and move into the shared `common` module once
it exists (owners in brackets):

- the parent POM (C)
- `ResourceServerConfig` - `JwtDecoder` / `JwtAuthenticationConverter` / CORS (A) - every other
  resource server (booking, catalog, notification) needs exactly this class, unchanged.
  `AuthenticationBeansConfig` (`PasswordEncoder` / `AuthenticationManager` / `JwtEncoder`) stays
  in identity-service forever: it is the only service that authenticates a password and issues a
  token.
- `IdentityExceptionHandler` (C)
- `CorrelationIdFilter` (D)
