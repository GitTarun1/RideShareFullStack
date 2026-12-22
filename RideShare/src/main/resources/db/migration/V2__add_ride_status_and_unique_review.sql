-- Phase 1 migration (never edit V1__init_schema.sql)
-- 1. Add soft-cancellation status to rides so history is preserved
ALTER TABLE rides
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER departure_time,
    ADD INDEX idx_rides_status_departure (status, departure_time);

-- 2. Safely deduplicate any existing duplicate (reviewer_id, ride_id) reviews,
--    keeping the latest review (highest id) before adding the unique constraint.
DELETE r1
FROM reviews r1
INNER JOIN reviews r2
    ON r1.reviewer_id = r2.reviewer_id
   AND r1.ride_id = r2.ride_id
   AND r1.ride_id IS NOT NULL
   AND r1.id < r2.id;

-- 3. Enforce one review per passenger per ride at the database level
ALTER TABLE reviews
    ADD CONSTRAINT uk_reviews_reviewer_ride UNIQUE (reviewer_id, ride_id);
