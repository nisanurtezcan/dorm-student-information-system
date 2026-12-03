-- Dormitory structure of the Šiauliai Academy case study. The layout is an approximation from the
-- observation. Two buildings (Old, New), five floors each, and on
-- every floor eight room pairs: room "A" is a double, room "B" a triple (101A, 101B ... 108A, 108B).
-- Prices are per person per month in EUR; values marked "estimated" were not known and can be changed
-- on the Room Types page.

-- 1)Room types and prices
INSERT INTO room_type (name, capacity, description) VALUES
    ('Double', 2, 'Room A of a room pair'),
    ('Triple', 3, 'Room B of a room pair');

INSERT INTO room_type_price (room_type_id, occupants, monthly_price, deposit)
SELECT t.id, p.occupants, p.price, p.deposit
FROM room_type t
JOIN (VALUES
    ('Double', 1, 155.00, 155.00),        --alone in a double
    ('Double', 2, 100.00, 100.00),        --standard: two people
    ('Triple', 1, 175.00, 175.00),        --alone in a triple
    ('Triple', 2, 115.00, 115.00),        --two people (estimated)
    ('Triple', 3,  75.00,  75.00)         --standard: three people (estimated)
) AS p(type_name, occupants, price, deposit) ON p.type_name = t.name;

-- 2)Dorm and buildings
INSERT INTO dorm (name) VALUES ('Šiauliai Academy Dormitory');

INSERT INTO building (dorm_id, name, floor_count)
SELECT d.id, b.name, 5
FROM dorm d CROSS JOIN (VALUES ('Old'), ('New')) AS b(name);

-- 3)Rooms: floors 1-5, pairs 01-08, A = Double and B = Triple (160 rooms, 400 beds)
INSERT INTO room (building_id, floor_no, room_number, capacity, room_type_id, active)
SELECT b.id, f, f::text || lpad(n::text, 2, '0') || s.suffix, t.capacity, t.id, TRUE
FROM building b
CROSS JOIN generate_series(1, 5) AS f
CROSS JOIN generate_series(1, 8) AS n
CROSS JOIN (VALUES ('A', 'Double'), ('B', 'Triple')) AS s(suffix, type_name)
JOIN room_type t ON t.name = s.type_name;
