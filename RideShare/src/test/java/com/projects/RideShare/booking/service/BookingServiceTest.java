package com.projects.RideShare.booking.service;

import com.projects.RideShare.booking.dto.BookingRequest;
import com.projects.RideShare.booking.dto.BookingResponse;
import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.event.BookingNotificationEvent;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.exception.BadRequestException;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private RideRepository rideRepository;
    @Mock
    private UserService userService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private BookingService bookingService;

    private User driver;
    private User passenger;
    private User stranger;
    private Ride ride;

    @BeforeEach
    void setUp() {
        driver = createUser(1L, "Driver", "driver@example.com");
        passenger = createUser(2L, "Passenger", "passenger@example.com");
        stranger = createUser(3L, "Stranger", "stranger@example.com");

        ride = new Ride();
        ride.setDriver(driver);
        ride.setSource("Gurgaon");
        ride.setDestination("Noida");
        ride.setAvailableSeats(2);
        ride.setPricePerSeat(new BigDecimal("150.00"));
        ride.setVehicleName("Honda City");
        ride.setDepartureTime(LocalDateTime.now().plusDays(1));
    }

    @Test
    void createBookingDecrementsSeatsAndSetsPending() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(rideRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(eq(2L), any(), anyList()))
                .thenReturn(false);
        when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking(new BookingRequest(10L, 2), "passenger@example.com");

        assertThat(ride.getAvailableSeats()).isZero();
        assertThat(response.bookingStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.totalPrice()).isEqualByComparingTo("300.00");

        ArgumentCaptor<BookingNotificationEvent> eventCaptor = ArgumentCaptor.forClass(BookingNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().type()).isEqualTo(BookingNotificationEvent.Type.REQUESTED);
        assertThat(eventCaptor.getValue().recipientEmail()).isEqualTo("driver@example.com");
    }

    @Test
    void createBookingRejectsOverbooking() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(rideRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(eq(2L), any(), anyList()))
                .thenReturn(false);

        assertThatThrownBy(() -> bookingService.createBooking(new BookingRequest(10L, 3), "passenger@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Not enough seats");
    }

    @Test
    void createBookingTranslatesDuplicateConstraintViolationToConflict() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(rideRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(eq(2L), any(), anyList()))
                .thenReturn(false);
        when(rideRepository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for uk_bookings_active_ride_passenger"));

        assertThatThrownBy(() -> bookingService.createBooking(new BookingRequest(10L, 1), "passenger@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already have an active booking");
    }

    @Test
    void createBookingRejectsDriverBookingOwnRide() {
        when(userService.findEntityByEmail("driver@example.com")).thenReturn(driver);
        when(rideRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> bookingService.createBooking(new BookingRequest(10L, 1), "driver@example.com"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void approveBookingRequiresDriverOwnership() {
        Booking booking = createBooking(BookingStatus.PENDING, 1);
        when(bookingRepository.findWithDetailsById(100L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.approveBooking(100L, stranger.getEmail()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void rejectBookingRestoresSeatsAndSetsRejectedStatus() {
        Booking booking = createBooking(BookingStatus.PENDING, 1);
        when(bookingRepository.findWithDetailsById(100L)).thenReturn(Optional.of(booking));
        when(rideRepository.findByIdForUpdate(any())).thenReturn(Optional.of(ride));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.rejectBooking(100L, driver.getEmail());

        assertThat(response.bookingStatus()).isEqualTo(BookingStatus.REJECTED);
        assertThat(ride.getAvailableSeats()).isEqualTo(3);

        ArgumentCaptor<BookingNotificationEvent> eventCaptor = ArgumentCaptor.forClass(BookingNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().type()).isEqualTo(BookingNotificationEvent.Type.REJECTED);
        assertThat(eventCaptor.getValue().recipientEmail()).isEqualTo("passenger@example.com");
    }

    @Test
    void createBookingRejectsCancelledRide() {
        ride.setStatus(RideStatus.CANCELLED);
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(rideRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> bookingService.createBooking(new BookingRequest(10L, 1), "passenger@example.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("cancelled");
    }

    @Test
    void completeBookingRejectsBeforeDepartureTime() {
        ride.setDepartureTime(LocalDateTime.now().plusHours(2));
        Booking booking = createBooking(BookingStatus.APPROVED, 1);
        when(bookingRepository.findWithDetailsById(100L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.completeBooking(100L, driver.getEmail()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("departure time");
    }

    @Test
    void completeBookingTransitionsApprovedToCompleted() {
        ride.setDepartureTime(LocalDateTime.now().minusHours(1));
        Booking booking = createBooking(BookingStatus.APPROVED, 1);
        when(bookingRepository.findWithDetailsById(100L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.completeBooking(100L, driver.getEmail());

        assertThat(response.bookingStatus()).isEqualTo(BookingStatus.COMPLETED);
    }

    private User createUser(Long id, String name, String email) {
        User user = new User();
        user.setId(id);
        user.setFullName(name);
        user.setEmail(email);
        user.setPassword("hashed");
        user.setRole(Role.USER);
        return user;
    }

    private Booking createBooking(BookingStatus status, int seats) {
        Booking booking = new Booking();
        booking.setRide(ride);
        booking.setPassenger(passenger);
        booking.setSeatsBooked(seats);
        booking.setBookingStatus(status);
        return booking;
    }
}
