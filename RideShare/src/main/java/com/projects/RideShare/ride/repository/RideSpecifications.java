package com.projects.RideShare.ride.repository;

import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class RideSpecifications {

    private RideSpecifications() {
    }

    public static Specification<Ride> withFilters(
            String source,
            String destination,
            LocalDate date,
            Integer minSeats,
            BigDecimal maxPrice) {
        return (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();

            // Always hide cancelled and expired (already departed) rides from search results
            predicates.add(cb.equal(root.get("status"), RideStatus.ACTIVE));
            predicates.add(cb.greaterThan(root.get("departureTime"), LocalDateTime.now()));

            if (source != null && !source.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("source")), "%" + source.trim().toLowerCase() + "%"));
            }
            if (destination != null && !destination.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("destination")), "%" + destination.trim().toLowerCase() + "%"));
            }
            if (date != null) {
                LocalDateTime start = date.atStartOfDay();
                LocalDateTime end = date.atTime(LocalTime.MAX);
                predicates.add(cb.between(root.get("departureTime"), start, end));
            }
            if (minSeats != null && minSeats > 0) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("availableSeats"), minSeats));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("pricePerSeat"), maxPrice));
            }

            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }
}
