package com.projects.RideShare.ride.repository;

import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RideSpecificationsTest {

    @Test
    @SuppressWarnings("unchecked")
    void withFiltersHidesCancelledAndExpiredRides() {
        Root<Ride> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path<Object> statusPath = mock(Path.class);
        Path<LocalDateTime> departureTimePath = mock(Path.class);

        when(root.get("status")).thenReturn(statusPath);
        when(root.<LocalDateTime>get("departureTime")).thenReturn(departureTimePath);
        when(cb.equal(statusPath, RideStatus.ACTIVE)).thenReturn(mock(Predicate.class));
        when(cb.greaterThan(eq(departureTimePath), any(LocalDateTime.class))).thenReturn(mock(Predicate.class));

        Specification<Ride> spec = RideSpecifications.withFilters(null, null, null, null, null);
        spec.toPredicate(root, query, cb);

        verify(cb).equal(statusPath, RideStatus.ACTIVE);
        verify(cb).greaterThan(eq(departureTimePath), any(LocalDateTime.class));
    }
}
