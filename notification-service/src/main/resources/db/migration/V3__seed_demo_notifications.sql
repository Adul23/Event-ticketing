INSERT INTO notifications (id, recipient_id, recipient_email, booking_id, type, status, subject, body,
                           scheduled_at, sent_at, read_at, created_at, version)
VALUES
    ('a1d0c0de-0000-4000-8000-000000000001', 'customer-demo-id', 'customer@demo.test',
     '6f1c2a7e-0000-4000-8000-000000000001', 'BOOKING_CONFIRMED', 'SENT',
     'Your tickets are confirmed',
     'Booking 6f1c2a7e-0000-4000-8000-000000000001 is confirmed. Seats: 1, 2. Total: 30000.00 KZT.',
     '2026-12-01 10:00:06+05', '2026-12-01 10:00:07+05', NULL, '2026-12-01 10:00:06+05', 1),
    ('a1d0c0de-0000-4000-8000-000000000002', 'customer-demo-id', 'customer@demo.test',
     '6f1c2a7e-0000-4000-8000-000000000001', 'REMINDER', 'PENDING',
     'Your event starts in 24 hours',
     'Reminder: the event of booking 6f1c2a7e-0000-4000-8000-000000000001 starts on 2027-03-15 14:00 UTC.',
     '2027-03-14 19:00:00+05', NULL, NULL, '2026-12-01 10:00:06+05', 0),
    ('a1d0c0de-0000-4000-8000-000000000003', 'customer-demo-id', 'customer@demo.test',
     '6f1c2a7e-0000-4000-8000-000000000002', 'BOOKING_CANCELLED', 'FAILED',
     'Your booking was cancelled',
     'Booking 6f1c2a7e-0000-4000-8000-000000000002 was cancelled: the payment was declined. Seats were released.',
     '2026-12-02 11:01:05+05', NULL, NULL, '2026-12-02 11:00:05+05', 3);

INSERT INTO deliveries (notification_id, attempt_no, channel, outcome, error, attempted_at)
VALUES ('a1d0c0de-0000-4000-8000-000000000001', 1, 'LOG', 'SUCCESS', NULL,                   '2026-12-01 10:00:07+05'),
       ('a1d0c0de-0000-4000-8000-000000000003', 1, 'LOG', 'FAILURE', 'mail server timeout', '2026-12-02 11:00:06+05'),
       ('a1d0c0de-0000-4000-8000-000000000003', 2, 'LOG', 'FAILURE', 'mail server timeout', '2026-12-02 11:00:37+05'),
       ('a1d0c0de-0000-4000-8000-000000000003', 3, 'LOG', 'FAILURE', 'mail server timeout', '2026-12-02 11:01:38+05');
