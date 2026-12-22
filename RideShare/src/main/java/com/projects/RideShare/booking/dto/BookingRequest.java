package com.projects.RideShare.booking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookingRequest(
        @NotNull(message = "Ride ID is required")
        Long rideId,

        @NotNull(message = "Seats booked is required")
        @Min(value = 1, message = "You must book at least 1 seat")
        @Max(value = 8, message = "You cannot book more than 8 seats at once")
        Integer seatsBooked
) {
}
