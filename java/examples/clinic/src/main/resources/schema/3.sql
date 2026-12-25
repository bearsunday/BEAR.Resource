-- The questionnaire before a booking; a booking until then has none
ALTER TABLE bookings ADD COLUMN symptoms VARCHAR(500);
ALTER TABLE bookings ADD COLUMN medicine VARCHAR(500);
