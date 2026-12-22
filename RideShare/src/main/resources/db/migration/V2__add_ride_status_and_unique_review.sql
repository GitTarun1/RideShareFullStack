-- 1. Add status column to rides
ALTER TABLE rides
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

-- 2. Add index for ride status and departure time
CREATE INDEX idx_rides_status_departure
    ON rides (status, departure_time);

-- 3. Remove duplicate reviews, keeping the latest review
DELETE r1
FROM reviews r1
INNER JOIN reviews r2
    ON r1.reviewer_id = r2.reviewer_id
   AND r1.ride_id = r2.ride_id
   AND r1.ride_id IS NOT NULL
   AND r1.id < r2.id;

-- 4. Enforce one review per passenger per ride
ALTER TABLE reviews
    ADD CONSTRAINT uk_reviews_reviewer_ride
        UNIQUE (reviewer_id, ride_id);