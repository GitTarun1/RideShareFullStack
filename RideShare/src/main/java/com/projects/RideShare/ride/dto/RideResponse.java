package com.projects.RideShare.ride.dto;

import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RideResponse(
        Long id,
        Long driverId,
        String driverName,
        String driverEmail,
        String source,
        String destination,
        int availableSeats,
        BigDecimal pricePerSeat,
        String vehicleName,
        LocalDateTime departureTime,
        RideStatus status,
        LocalDateTime createdAt
) {
    public static RideResponse from(Ride ride) {
        return new RideResponse(
                ride.getId(),
                ride.getDriver().getId(),
                ride.getDriver().getFullName(),
                ride.getDriver().getEmail(),
                ride.getSource(),
                ride.getDestination(),
                ride.getAvailableSeats(),
                ride.getPricePerSeat(),
                ride.getVehicleName(),
                ride.getDepartureTime(),
                ride.getStatus(),
                ride.getCreatedAt()
        );
    }
}
