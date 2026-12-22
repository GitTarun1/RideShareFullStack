package com.projects.RideShare.ride.service;

import com.projects.RideShare.common.dto.PageResponse;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.common.exception.ResourceNotFoundException;
import com.projects.RideShare.ride.dto.RideRequest;
import com.projects.RideShare.ride.dto.RideResponse;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.ride.repository.RideSpecifications;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class RideService {

    private static final Logger log = LoggerFactory.getLogger(RideService.class);

    private final RideRepository rideRepository;
    private final UserService userService;

    public RideService(RideRepository rideRepository, UserService userService) {
        this.rideRepository = rideRepository;
        this.userService = userService;
    }

    @Transactional
    public RideResponse createRide(RideRequest request, String driverEmail) {
        User driver = userService.findEntityByEmail(driverEmail);

        Ride ride = new Ride();
        ride.setDriver(driver);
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
        applyRideFields(ride, request);
        return RideResponse.from(rideRepository.save(ride));
    }

    @Transactional
    public void deleteRide(Long id, String requesterEmail) {
        Ride ride = rideRepository.findWithDriverById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        verifyOwnership(ride, requesterEmail);
        rideRepository.delete(ride);
        log.info("Ride {} deleted by {}", id, requesterEmail);
    }

    private void verifyOwnership(Ride ride, String requesterEmail) {
        if (!ride.getDriver().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ForbiddenException("You can only modify or delete your own rides");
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
