package com.projects.RideShare.ride.service;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.event.BookingNotificationEvent;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.dto.PageResponse;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.common.exception.ResourceNotFoundException;
import com.projects.RideShare.ride.dto.RideRequest;
import com.projects.RideShare.ride.dto.RideResponse;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.ride.repository.RideSpecifications;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RideService {

    private static final Logger log = LoggerFactory.getLogger(RideService.class);

    private final RideRepository rideRepository;
    private final BookingRepository bookingRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    public RideService(
            RideRepository rideRepository,
            BookingRepository bookingRepository,
            UserService userService,
            ApplicationEventPublisher eventPublisher) {
        this.rideRepository = rideRepository;
        this.bookingRepository = bookingRepository;
        this.userService = userService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RideResponse createRide(RideRequest request, String driverEmail) {
        User driver = userService.findEntityByEmail(driverEmail);

        Ride ride = new Ride();
        ride.setDriver(driver);
        ride.setStatus(RideStatus.ACTIVE);
        applyRideFields(ride, request);

        Ride saved = rideRepository.save(ride);
        log.info("Ride {} published by user {}", saved.getId(), driver.getId());
        return RideResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<RideResponse> searchRides(
            String source,
            String destination,
            LocalDate date,
            Integer minSeats,
            BigDecimal maxPrice,
            Pageable pageable) {
        Specification<Ride> spec = RideSpecifications.withFilters(source, destination, date, minSeats, maxPrice);
        Page<RideResponse> page = rideRepository.findAll(spec, pageable).map(RideResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<RideResponse> getMyRides(String driverEmail, Pageable pageable) {
        User driver = userService.findEntityByEmail(driverEmail);
        Page<RideResponse> page = rideRepository.findByDriverId(driver.getId(), pageable).map(RideResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public RideResponse getRideById(Long id) {
        Ride ride = rideRepository.findWithDriverById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));
        return RideResponse.from(ride);
    }

    @Transactional
    public RideResponse updateRide(Long id, RideRequest request, String requesterEmail) {
        Ride ride = rideRepository.findWithDriverById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        verifyOwnership(ride, requesterEmail);
        if (ride.getStatus() == RideStatus.CANCELLED) {
            throw new ConflictException("Cancelled rides cannot be updated");
        }
        applyRideFields(ride, request);
        return RideResponse.from(rideRepository.save(ride));
    }

    @Transactional
    public RideResponse cancelRide(Long id, String requesterEmail) {
        Ride ride = rideRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        verifyOwnership(ride, requesterEmail);
        if (ride.getStatus() == RideStatus.CANCELLED) {
            throw new ConflictException("Ride is already cancelled");
        }
        if (!ride.getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new ConflictException("Cannot cancel a ride after its departure time");
        }

        ride.setStatus(RideStatus.CANCELLED);

        List<Booking> activeBookings = bookingRepository.findByRideIdAndBookingStatusIn(
                ride.getId(),
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED)
        );
        int seatsToRestore = 0;
        for (Booking booking : activeBookings) {
            booking.setBookingStatus(BookingStatus.CANCELLED);
            seatsToRestore += booking.getSeatsBooked();
        }
        if (!activeBookings.isEmpty()) {
            bookingRepository.saveAll(activeBookings);
            for (Booking booking : activeBookings) {
                eventPublisher.publishEvent(
                        BookingNotificationEvent.forPassengerStatusChange(
                                booking,
                                BookingNotificationEvent.Type.CANCELLED
                        )
                );
            }
        }
        ride.setAvailableSeats(ride.getAvailableSeats() + seatsToRestore);

        Ride saved = rideRepository.save(ride);
        log.info("Ride {} cancelled by {} ({} active booking(s) cancelled)", id, requesterEmail, activeBookings.size());
        return RideResponse.from(saved);
    }

    private void verifyOwnership(Ride ride, String requesterEmail) {
        if (!ride.getDriver().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ForbiddenException("You can only modify or cancel your own rides");
        }
    }

    private void applyRideFields(Ride ride, RideRequest request) {
        ride.setSource(request.source().trim());
        ride.setDestination(request.destination().trim());
        ride.setAvailableSeats(request.availableSeats());
        ride.setPricePerSeat(request.pricePerSeat());
        ride.setVehicleName(request.vehicleName().trim());
        ride.setDepartureTime(request.departureTime());
    }
}
