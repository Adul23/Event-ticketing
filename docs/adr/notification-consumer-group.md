# ADR: Notification is a separate service with its own consumer group

- Status: accepted
- Author: Расул (role D)

## Context

When a booking is confirmed or cancelled, the buyer must be told, and a reminder must go out 24 hours before the event. The purchase itself is the booking ↔ catalog saga over Kafka (`bookings.events`, `seats.events`). The notification step must not slow that saga down or be able to break it.

The options:

1. Booking sends e-mails itself, inside the saga.
2. Booking calls a notification REST endpoint after each status change.
3. A separate notification-service reads `bookings.events` in its own consumer group.

## Decision

Option 3. notification-service consumes `bookings.events` with `groupId = notification-service`. Catalog uses its own group, `catalog-service`. Kafka gives each group every message, so both services read the same events independently (week 11, slide 21).

- Notification reacts to the outcome of the purchase and does not take part in it. It never publishes events back.
- `BookingConfirmed` and `BookingCancelled` carry everything needed for the message: buyer, e-mail, event title, `startsAt`, seats, amount and reason. Notification therefore never calls booking or catalog back (week 11, slide 9).
- The consumer only stores notifications as `PENDING`. A `@Scheduled` dispatcher sends them later. A slow mail server therefore never blocks the Kafka consumer, and the same mechanism handles reminders and retries.
- Idempotency: `processed_events` (`messageId`, `ON CONFLICT DO NOTHING`) in the same transaction as the new notifications, plus a unique `(booking_id, type)`.
- Errors: 2 retries one second apart, then `bookings.events.DLT`. Broken or invalid messages go straight to the DLT.

## Consequences

- If notification-service is down, buying tickets still works. After a restart it continues from its committed offset and sends the missed notifications. This can be shown in the demo.
- A notification can arrive a few seconds after the booking status changes (eventual consistency). For e-mail this is fine.
- Option 2 was rejected: it would make booking depend on notification being up, which means a timeout, a circuit breaker and lost messages when it is down.
- Option 1 was rejected: it mixes two responsibilities in booking and makes the saga wait for SMTP.
- The event contract is shared with booking. Fields can be added without breaking us (tolerant reader: unknown fields are ignored). Removing or renaming a field needs a new `schemaVersion`.
