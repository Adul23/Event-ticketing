-- Demo data, matching the other services' seeds:
--   organizer_id 'organizer-demo-id'      -> identity-service V3 seeded ORGANIZER
--   event 1, seats 1-3 'A-1'..'A-3' 15000 -> booking-service V3: booking ...0001 bought seats 1, 2 (SOLD here),
--                                            booking ...0002 (seat 3) was declined, so seat 3 is AVAILABLE
INSERT INTO events (id, organizer_id, title, description, venue, starts_at, currency, status,
                    created_at, updated_at, version)
VALUES (1, 'organizer-demo-id', 'KBTU Winter Gala Concert', 'Symphony orchestra and student choir',
        'KBTU Main Hall, Almaty', '2027-03-15 19:00:00+05', 'KZT', 'ON_SALE',
        '2026-11-20 10:00:00+05', '2026-11-20 10:00:00+05', 0),
       (2, 'organizer-demo-id', 'Almaty Jazz Night', 'Three bands, one night',
        'Almaty Arena', '2027-04-20 20:00:00+05', 'KZT', 'ON_SALE',
        '2026-11-21 10:00:00+05', '2026-11-21 10:00:00+05', 0),
       (3, 'organizer-demo-id', 'Spring Football Cup Final', NULL,
        'Central Stadium, Almaty', '2027-05-10 18:00:00+05', 'KZT', 'DRAFT',
        '2026-11-22 10:00:00+05', '2026-11-22 10:00:00+05', 0);

-- event 1: ids 1-10 row A (15000), ids 11-20 row B (10000)
INSERT INTO seats (id, event_id, label, price_amount, status)
SELECT g, 1, 'A-' || g, 15000.00, 'AVAILABLE' FROM generate_series(1, 10) AS g;
INSERT INTO seats (id, event_id, label, price_amount, status)
SELECT 10 + g, 1, 'B-' || g, 10000.00, 'AVAILABLE' FROM generate_series(1, 10) AS g;
-- event 2: ids 21-30 row C (8000)
INSERT INTO seats (id, event_id, label, price_amount, status)
SELECT 20 + g, 2, 'C-' || g, 8000.00, 'AVAILABLE' FROM generate_series(1, 10) AS g;
-- event 3: ids 31-35 row D (5000)
INSERT INTO seats (id, event_id, label, price_amount, status)
SELECT 30 + g, 3, 'D-' || g, 5000.00, 'AVAILABLE' FROM generate_series(1, 5) AS g;

UPDATE seats SET status = 'SOLD', booking_id = '6f1c2a7e-0000-4000-8000-000000000001', version = 2
WHERE id IN (1, 2);

-- explicit ids above: move the identity sequences past them
SELECT setval(pg_get_serial_sequence('events', 'id'), (SELECT max(id) FROM events));
SELECT setval(pg_get_serial_sequence('seats', 'id'), (SELECT max(id) FROM seats));
