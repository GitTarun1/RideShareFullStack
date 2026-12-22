package com.projects.RideShare.booking.dto;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.ride.entity.Ride;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long rideId,
        Long passengerId,
        String passengerName,
        String passengerEmail,
        Long driverId,
        String driverName,
        String driverEmail,
        String source,
        String destination,
        String vehicleName,
        LocalDateTime departureTime,
        BigDecimal pricePerSeat,
        BigDecimal totalPrice,
        int seatsBooked,
        BookingStatus bookingStatus,
        LocalDateTime createdAt
) {
    public static BookingResponse from(Booking booking) {
        Ride ride = booking.getRide();
        BigDecimal totalPrice = ride.getPricePerSeat().multiply(BigDecimal.valueOf(booking.getSeatsBooked()));
        return new BookingResponse(
                booking.getId(),
                ride.getId(),
                booking.getPassenger().getId(),
                booking.getPassenger().getFullName(),
                booking.getPassenger().getEmail(),
                ride.getDriver().getId(),
                ride.getDriver().getFullName(),
                ride.getDriver().getEmail(),
                ride.getSource(),
                ride.getDestination(),
                ride.getVehicleName(),
                ride.getDepartureTime(),
                ride.getPricePerSeat(),
                totalPrice,
                booking.getSeatsBooked(),
                booking.getBookingStatus(),
                booking.getCreatedAt()
        );
    }
}
