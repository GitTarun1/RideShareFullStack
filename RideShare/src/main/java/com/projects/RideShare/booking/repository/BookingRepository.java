package com.projects.RideShare.booking.repository;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"ride", "ride.driver", "passenger"})
    Page<Booking> findByPassengerId(Long passengerId, Pageable pageable);

    @EntityGraph(attributePaths = {"ride", "ride.driver", "passenger"})
    Page<Booking> findByRideDriverId(Long driverId, Pageable pageable);

    @EntityGraph(attributePaths = {"ride", "ride.driver", "passenger"})
    Optional<Booking> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"ride", "ride.driver", "passenger"})
    List<Booking> findByPassengerIdAndBookingStatusIn(Long passengerId, Collection<BookingStatus> statuses);

    @EntityGraph(attributePaths = {"ride", "ride.driver", "passenger"})
    List<Booking> findByRideIdAndBookingStatusIn(Long rideId, Collection<BookingStatus> statuses);

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.passenger.id = :passengerId
              AND b.ride.driver.id = :driverId
              AND b.bookingStatus IN :statuses
            """)
    boolean existsEligibleBookingForReview(
            @Param("passengerId") Long passengerId,
            @Param("driverId") Long driverId,
            @Param("statuses") Collection<BookingStatus> statuses);

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.passenger.id = :passengerId
              AND b.ride.id = :rideId
              AND b.bookingStatus IN :statuses
            """)
    boolean existsByPassengerIdAndRideIdAndBookingStatusIn(
            @Param("passengerId") Long passengerId,
            @Param("rideId") Long rideId,
            @Param("statuses") Collection<BookingStatus> statuses);
}
