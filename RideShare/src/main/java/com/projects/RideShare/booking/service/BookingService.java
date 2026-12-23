package com.projects.RideShare.booking.service;

import com.projects.RideShare.booking.dto.BookingRequest;
import com.projects.RideShare.booking.dto.BookingResponse;
import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.event.BookingNotificationEvent;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.dto.PageResponse;
import com.projects.RideShare.common.exception.BadRequestException;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.common.exception.ResourceNotFoundException;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final RideRepository rideRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    public BookingService(
            BookingRepository bookingRepository,
            RideRepository rideRepository,
            UserService userService,
            ApplicationEventPublisher eventPublisher) {
        this.bookingRepository = bookingRepository;
        this.rideRepository = rideRepository;
        this.userService = userService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponse createBooking(BookingRequest request, String passengerEmail) {
        User passenger = userService.findEntityByEmail(passengerEmail);

        // Lock the ride row to prevent concurrent overbooking
        Ride ride = rideRepository.findByIdForUpdate(request.rideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver().getId().equals(passenger.getId())) {
            throw new BadRequestException("You cannot book your own ride");
        }

        if (ride.getStatus() == RideStatus.CANCELLED) {
            throw new ConflictException("This ride has been cancelled");
        }

        if (ride.getDepartureTime().isBefore(LocalDateTime.now())) {
            throw new ConflictException("This ride has already departed");
        }

        boolean alreadyBooked = bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(
                passenger.getId(),
                ride.getId(),
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED)
        );
        if (alreadyBooked) {
            throw new ConflictException("You already have an active booking for this ride");
        }

        if (ride.getAvailableSeats() < request.seatsBooked()) {
            throw new ConflictException("Not enough seats available for this ride");
        }

        ride.setAvailableSeats(ride.getAvailableSeats() - request.seatsBooked());
        rideRepository.save(ride);

        Booking booking = new Booking();
        booking.setRide(ride);
        booking.setPassenger(passenger);
        booking.setSeatsBooked(request.seatsBooked());
        booking.setBookingStatus(BookingStatus.PENDING);

        Booking saved;
        try {
            saved = bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("You already have an active booking for this ride");
        }
        log.info("Booking {} created for ride {} by user {} ({} seat(s))",
                saved.getId(), ride.getId(), passenger.getId(), request.seatsBooked());
        eventPublisher.publishEvent(BookingNotificationEvent.forDriverNewRequest(saved));
        return BookingResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getBookingsForUser(String passengerEmail, Pageable pageable) {
        User passenger = userService.findEntityByEmail(passengerEmail);
        Page<BookingResponse> page = bookingRepository.findByPassengerId(passenger.getId(), pageable)
                .map(BookingResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getBookingsForDriver(String driverEmail, Pageable pageable) {
        User driver = userService.findEntityByEmail(driverEmail);
        Page<BookingResponse> page = bookingRepository.findByRideDriverId(driver.getId(), pageable)
                .map(BookingResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public BookingResponse approveBooking(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);
        verifyDriverOwnership(booking, requesterEmail, "Only the ride driver can approve this booking");

        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Only pending bookings can be approved");
        }

        booking.setBookingStatus(BookingStatus.APPROVED);
        Booking saved = bookingRepository.save(booking);
        log.info("Booking {} approved by driver {}", bookingId, requesterEmail);
        eventPublisher.publishEvent(
                BookingNotificationEvent.forPassengerStatusChange(saved, BookingNotificationEvent.Type.APPROVED)
        );
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse rejectBooking(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);
        verifyDriverOwnership(booking, requesterEmail, "Only the ride driver can reject this booking");

        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Only pending bookings can be rejected");
        }

        restoreSeats(booking);
        booking.setBookingStatus(BookingStatus.REJECTED);
        Booking saved = bookingRepository.save(booking);
        log.info("Booking {} rejected by driver {}", bookingId, requesterEmail);
        eventPublisher.publishEvent(
                BookingNotificationEvent.forPassengerStatusChange(saved, BookingNotificationEvent.Type.REJECTED)
        );
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);

        boolean isPassenger = booking.getPassenger().getEmail().equalsIgnoreCase(requesterEmail);
        boolean isDriver = booking.getRide().getDriver().getEmail().equalsIgnoreCase(requesterEmail);
        if (!isPassenger && !isDriver) {
            throw new ForbiddenException("You do not have permission to cancel this booking");
        }

        if (booking.getBookingStatus() != BookingStatus.PENDING
                && booking.getBookingStatus() != BookingStatus.APPROVED) {
            throw new ConflictException("This booking cannot be cancelled in its current status");
        }

        restoreSeats(booking);
        booking.setBookingStatus(BookingStatus.CANCELLED);
        Booking saved = bookingRepository.save(booking);
        log.info("Booking {} cancelled by {}", bookingId, requesterEmail);
        eventPublisher.publishEvent(
                BookingNotificationEvent.forPassengerStatusChange(saved, BookingNotificationEvent.Type.CANCELLED)
        );
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse completeBooking(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);
        verifyDriverOwnership(booking, requesterEmail, "Only the ride driver can complete this booking");

        if (booking.getBookingStatus() != BookingStatus.APPROVED) {
            throw new ConflictException("Only approved bookings can be marked as completed");
        }

        if (booking.getRide().getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new ConflictException("A booking can only be marked as completed after the ride's departure time");
        }

        booking.setBookingStatus(BookingStatus.COMPLETED);
        Booking saved = bookingRepository.save(booking);
        log.info("Booking {} completed by driver {}", bookingId, requesterEmail);
        return BookingResponse.from(saved);
    }

    private Booking findBookingWithDetails(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private void verifyDriverOwnership(Booking booking, String requesterEmail, String errorMessage) {
        if (!booking.getRide().getDriver().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ForbiddenException(errorMessage);
        }
    }

    private void restoreSeats(Booking booking) {
        Ride ride = rideRepository.findByIdForUpdate(booking.getRide().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));
        ride.setAvailableSeats(ride.getAvailableSeats() + booking.getSeatsBooked());
        rideRepository.save(ride);
    }
}
