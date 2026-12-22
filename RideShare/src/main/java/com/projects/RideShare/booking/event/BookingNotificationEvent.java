package com.projects.RideShare.booking.event;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.ride.entity.Ride;

import java.time.LocalDateTime;

public record BookingNotificationEvent(
        Type type,
        Long bookingId,
        String recipientEmail,
        String recipientName,
        String otherPartyName,
        String source,
        String destination,
        LocalDateTime departureTime,
        int seatsBooked
) {
    public enum Type {
        REQUESTED,
        APPROVED,
        REJECTED,
        CANCELLED
    }

    public static BookingNotificationEvent forDriverNewRequest(Booking booking) {
        Ride ride = booking.getRide();
        return new BookingNotificationEvent(
                Type.REQUESTED,
                booking.getId(),
                ride.getDriver().getEmail(),
                ride.getDriver().getFullName(),
                booking.getPassenger().getFullName(),
                ride.getSource(),
                ride.getDestination(),
                ride.getDepartureTime(),
                booking.getSeatsBooked()
        );
    }

    public static BookingNotificationEvent forPassengerStatusChange(Booking booking, Type type) {
        Ride ride = booking.getRide();
        return new BookingNotificationEvent(
                type,
                booking.getId(),
                booking.getPassenger().getEmail(),
                booking.getPassenger().getFullName(),
                ride.getDriver().getFullName(),
                ride.getSource(),
                ride.getDestination(),
                ride.getDepartureTime(),
                booking.getSeatsBooked()
        );
    }
}
