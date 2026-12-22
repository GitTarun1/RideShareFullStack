package com.projects.RideShare.ride.service;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.event.BookingNotificationEvent;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.ride.dto.RideRequest;
import com.projects.RideShare.ride.dto.RideResponse;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RideServiceTest {

    @Mock
    private RideRepository rideRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserService userService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private RideService rideService;

    private User owner;
    private Ride ride;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setFullName("Owner");
        owner.setEmail("owner@example.com");
        owner.setRole(Role.USER);

        ride = new Ride();
        ride.setDriver(owner);
        ride.setSource("Gurgaon");
        ride.setDestination("Noida");
        ride.setAvailableSeats(1);
        ride.setPricePerSeat(new BigDecimal("150.00"));
        ride.setVehicleName("Swift");
        ride.setDepartureTime(LocalDateTime.now().plusDays(2));
        ride.setStatus(RideStatus.ACTIVE);
    }

    @Test
    void updateAndCancelRequireOwner() {
        when(rideRepository.findWithDriverById(5L)).thenReturn(Optional.of(ride));
        when(rideRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(ride));

        RideRequest req = new RideRequest(
                "A", "B", 2, new BigDecimal("100.00"), "Swift", LocalDateTime.now().plusDays(2)
        );

        assertThatThrownBy(() -> rideService.updateRide(5L, req, "other@example.com"))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> rideService.cancelRide(5L, "other@example.com"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void cancelRideCancelsActiveBookingsAndPreservesHistory() {
        User p1 = new User();
        p1.setId(2L);
        p1.setFullName("Passenger 1");
        p1.setEmail("p1@example.com");

        User p2 = new User();
        p2.setId(3L);
        p2.setFullName("Passenger 2");
        p2.setEmail("p2@example.com");

        Booking pending = new Booking();
        pending.setRide(ride);
        pending.setPassenger(p1);
        pending.setSeatsBooked(1);
        pending.setBookingStatus(BookingStatus.PENDING);

        Booking approved = new Booking();
        approved.setRide(ride);
        approved.setPassenger(p2);
        approved.setSeatsBooked(2);
        approved.setBookingStatus(BookingStatus.APPROVED);

        when(rideRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(ride));
        when(bookingRepository.findByRideIdAndBookingStatusIn(
                any(),
                eq(List.of(BookingStatus.PENDING, BookingStatus.APPROVED))
        )).thenReturn(List.of(pending, approved));
        when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));

        RideResponse response = rideService.cancelRide(5L, "owner@example.com");

        assertThat(response.status()).isEqualTo(RideStatus.CANCELLED);
        assertThat(pending.getBookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(approved.getBookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(ride.getAvailableSeats()).isEqualTo(4);
        verify(bookingRepository).saveAll(List.of(pending, approved));
        verify(eventPublisher, times(2)).publishEvent(any(BookingNotificationEvent.class));
    }

    @Test
    void cancelRideRejectsAlreadyCancelledRide() {
        ride.setStatus(RideStatus.CANCELLED);
        when(rideRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> rideService.cancelRide(5L, "owner@example.com"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void cancelRideRejectsAfterDepartureTime() {
        ride.setDepartureTime(LocalDateTime.now().minusMinutes(5));
        when(rideRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> rideService.cancelRide(5L, "owner@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("departure time");
    }

    @Test
    void updateRideRejectsCancelledRide() {
        ride.setStatus(RideStatus.CANCELLED);
        when(rideRepository.findWithDriverById(5L)).thenReturn(Optional.of(ride));

        RideRequest req = new RideRequest(
                "A", "B", 2, new BigDecimal("100.00"), "Swift", LocalDateTime.now().plusDays(2)
        );

        assertThatThrownBy(() -> rideService.updateRide(5L, req, "owner@example.com"))
                .isInstanceOf(ConflictException.class);
    }
}
