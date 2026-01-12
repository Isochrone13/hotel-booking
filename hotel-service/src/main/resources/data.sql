-- ===== HOTELS =====
INSERT INTO hotels (id, name, city, address) VALUES (1, 'Hotel Alpha', 'City', 'Alpha Street 1');
INSERT INTO hotels (id, name, city, address) VALUES (2, 'Hotel Beta',  'City', 'Beta Avenue 10');

-- ===== ROOMS =====
INSERT INTO rooms (id, hotel_id, number, available, times_booked) VALUES (1, 1, 101, TRUE, 0);
INSERT INTO rooms (id, hotel_id, number, available, times_booked) VALUES (2, 1, 102, TRUE, 0);
INSERT INTO rooms (id, hotel_id, number, available, times_booked) VALUES (3, 2, 201, TRUE, 0);
