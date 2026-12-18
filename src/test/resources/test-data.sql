
TRUNCATE TABLE ticket_claims, ticket_types, events
RESTART IDENTITY CASCADE;

INSERT INTO events (name, venue, starts_at)
VALUES
    ('Highlife Night', 'Accra Arena', '2026-12-19 20:00:00'),
    ('Tech in Kumasi', 'Kumasi City Hall', '2027-01-23 09:00:00');

INSERT INTO ticket_types (event_id, name, price, capacity)
VALUES
    (1, 'General admission', 150.00, 500),
    (1, 'Early bird', 100.00, 50),
    (2, 'Conference pass', 300.00, 5);
