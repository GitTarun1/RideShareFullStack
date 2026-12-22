-- Prevent duplicate active (PENDING or APPROVED) bookings per (ride_id, passenger_id).
-- Never edit V1__init_schema.sql or V2__add_ride_status_and_unique_review.sql.

-- 1. Safely cancel any older duplicate active bookings, keeping the newest row (highest id).
UPDATE bookings b1
INNER JOIN bookings b2
    ON b1.ride_id = b2.ride_id
   AND b1.passenger_id = b2.passenger_id
   AND b1.booking_status IN ('PENDING', 'APPROVED')
   AND b2.booking_status IN ('PENDING', 'APPROVED')
   AND b1.id < b2.id
SET b1.booking_status = 'CANCELLED';

-- 2. MySQL UNIQUE indexes allow multiple NULL values, so using a generated column
--    that is 1 for active statuses and NULL for historical statuses enforces
--    at most one active booking per user per ride while keeping full history.
ALTER TABLE bookings
    ADD COLUMN active_booking_key TINYINT
        GENERATED ALWAYS AS (
            CASE WHEN booking_status IN ('PENDING', 'APPROVED') THEN 1 ELSE NULL END
        ) STORED,
    ADD CONSTRAINT uk_bookings_active_ride_passenger
        UNIQUE (ride_id, passenger_id, active_booking_key);
