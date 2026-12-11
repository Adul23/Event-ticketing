-- Demo data. TO AGREE before the demo:
--   id 'customer-demo-id'  -> buyer_id of B's seeded bookings (booking-service V3)
--   id 'organizer-demo-id' -> should own C's seeded events (catalog-service), once seeded
-- Passwords below (bcrypt, cost 10) are demo-only and never reused for a real account:
--   customer@demo.test  / Customer123!
--   organizer@demo.test / Organizer123!
--   admin@demo.test      / Admin123!

INSERT INTO app_user (id, email, password_hash, enabled, created_at, updated_at)
VALUES ('customer-demo-id', 'customer@demo.test',
        '{bcrypt}$2a$10$WMhfGCJUqFhtrasbXOsEhe3cnXx0DLevKo.cpoVK2ffu4hPFi.szC',
        TRUE, '2026-12-01 09:00:00+05', '2026-12-01 09:00:00+05'),
       ('organizer-demo-id', 'organizer@demo.test',
        '{bcrypt}$2a$10$WNauhAjrbz0j8aOQEg9f7uUZsp4tT48RjUI7.Mhzg6YujKNJHvUV.',
        TRUE, '2026-12-01 09:00:00+05', '2026-12-01 09:00:00+05'),
       ('admin-demo-id', 'admin@demo.test',
        '{bcrypt}$2a$10$YY9Bq4ydJuEE95mmAiz3CuZ1ZrnNl0P2eSQDq71gJ3yGK1T3uY1zG',
        TRUE, '2026-12-01 09:00:00+05', '2026-12-01 09:00:00+05');

INSERT INTO user_role (user_id, role)
VALUES ('customer-demo-id', 'CUSTOMER'),
       ('organizer-demo-id', 'ORGANIZER'),
       ('admin-demo-id', 'ADMIN');
