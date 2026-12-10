-- Demo data. TO AGREE before the demo:
--   buyer_id 'customer-demo-id' -> the sub of A's seeded CUSTOMER user
--   event_id 1, seat ids 1..3   -> ids from C's catalog seeds (seats 1, 2 must be SOLD there)
-- card_fingerprint here is a dummy value: seeds never contain real card data.

INSERT INTO bookings (id, buyer_id, event_id, event_starts_at, status, status_reason,
                      total_amount, currency, card_last4, card_fingerprint, payment_reference, payment_status,
                      created_at, updated_at, version)
VALUES ('6f1c2a7e-0000-4000-8000-000000000001', 'customer-demo-id', 1, '2027-03-15 19:00:00+05',
        'CONFIRMED', NULL, 30000.00, 'KZT', '4242', repeat('0', 64), 'stub-seed-1', 'CAPTURED',
        '2026-12-01 10:00:00+05', '2026-12-01 10:00:05+05', 1),
       ('6f1c2a7e-0000-4000-8000-000000000002', 'customer-demo-id', 1, '2027-03-15 19:00:00+05',
        'CANCELLED', 'PAYMENT_DECLINED', 15000.00, 'KZT', '0002', repeat('0', 64), 'stub-decline-seed-2', 'DECLINED',
        '2026-12-02 11:00:00+05', '2026-12-02 11:00:04+05', 1);

INSERT INTO booking_items (booking_id, seat_id, seat_label, price_amount)
VALUES ('6f1c2a7e-0000-4000-8000-000000000001', 1, 'A-1', 15000.00),
       ('6f1c2a7e-0000-4000-8000-000000000001', 2, 'A-2', 15000.00),
       ('6f1c2a7e-0000-4000-8000-000000000002', 3, 'A-3', 15000.00);
