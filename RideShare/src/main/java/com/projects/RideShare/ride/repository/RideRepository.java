package com.projects.RideShare.ride.repository;

import com.projects.RideShare.ride.entity.Ride;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RideRepository extends JpaRepository<Ride, Long>, JpaSpecificationExecutor<Ride> {

    @Override
    @EntityGraph(attributePaths = "driver")
    Page<Ride> findAll(Specification<Ride> spec, Pageable pageable);

    @EntityGraph(attributePaths = "driver")
    Page<Ride> findByDriverId(Long driverId, Pageable pageable);

    @EntityGraph(attributePaths = "driver")
    Optional<Ride> findWithDriverById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Ride r JOIN FETCH r.driver WHERE r.id = :id")
    Optional<Ride> findByIdForUpdate(@Param("id") Long id);
}
