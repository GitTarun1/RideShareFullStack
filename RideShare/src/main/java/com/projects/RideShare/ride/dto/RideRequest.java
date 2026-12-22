package com.projects.RideShare.ride.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RideRequest(
        @NotBlank(message = "Source is required")
        @Size(max = 150, message = "Source must not exceed 150 characters")
        String source,

        @NotBlank(message = "Destination is required")
        @Size(max = 150, message = "Destination must not exceed 150 characters")
        String destination,

        @NotNull(message = "Available seats is required")
        @Min(value = 1, message = "Available seats must be at least 1")
        @Max(value = 8, message = "Available seats cannot exceed 8")
        Integer availableSeats,

        @NotNull(message = "Price per seat is required")
        @DecimalMin(value = "0.00", message = "Price per seat cannot be negative")
        BigDecimal pricePerSeat,

        @NotBlank(message = "Vehicle details are required")
        @Size(max = 120, message = "Vehicle details must not exceed 120 characters")
        String vehicleName,

        @NotNull(message = "Departure date and time is required")
        @Future(message = "Departure time must be in the future")
        LocalDateTime departureTime
) {
}
