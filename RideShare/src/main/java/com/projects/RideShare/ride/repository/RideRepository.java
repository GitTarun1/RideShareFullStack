package com.projects.RideShare.ride.repository;

import com.projects.RideShare.ride.entity.Ride;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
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

    // Native query avoids Hibernate 7's "FOR UPDATE OF <alias>" syntax, which TiDB rejects
    @Query(value = "SELECT * FROM rides WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Ride> findByIdForUpdate(@Param("id") Long id);
}
