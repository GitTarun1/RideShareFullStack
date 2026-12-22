package com.projects.RideShare.booking.event;

import com.projects.RideShare.common.notification.EmailNotificationService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.format.DateTimeFormatter;

@Component
public class BookingNotificationListener {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EmailNotificationService emailNotificationService;

    public BookingNotificationListener(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleBookingNotification(BookingNotificationEvent event) {
        String departure = event.departureTime() != null ? event.departureTime().format(FORMATTER) : "TBD";
        String route = event.source() + " -> " + event.destination();

        String subject;
        String body;

        switch (event.type()) {
            case REQUESTED -> {
                subject = "RideShare: New seat request for " + route;
                body = """
                        Hi %s,

                        %s requested %d seat(s) on your ride: %s (departs %s).
                        Booking request ID: #%s.

                        Open My Rides in RideShare to approve or reject this request.
                        """.formatted(
                        event.recipientName(),
                        event.otherPartyName(),
                        event.seatsBooked(),
                        route,
                        departure,
                        event.bookingId()
                );
            }
            case APPROVED -> {
                subject = "RideShare: Booking approved for " + route;
                body = """
                        Hi %s,

                        Good news! %s approved your request for %d seat(s) on: %s (departs %s).
                        Booking ID: #%s.
                        """.formatted(
                        event.recipientName(),
                        event.otherPartyName(),
                        event.seatsBooked(),
                        route,
                        departure,
                        event.bookingId()
                );
            }
            case REJECTED -> {
                subject = "RideShare: Booking rejected for " + route;
                body = """
                        Hi %s,

                        %s could not accept your request for %d seat(s) on: %s (departs %s).
                        Booking ID: #%s.

                        Please check the dashboard for other available rides.
                        """.formatted(
                        event.recipientName(),
                        event.otherPartyName(),
                        event.seatsBooked(),
                        route,
                        departure,
                        event.bookingId()
                );
            }
            case CANCELLED -> {
                subject = "RideShare: Booking cancelled for " + route;
                body = """
                        Hi %s,

                        Your booking (#%s) for %d seat(s) on %s (departs %s) with driver %s has been cancelled.
                        """.formatted(
                        event.recipientName(),
                        event.bookingId(),
                        event.seatsBooked(),
                        route,
                        departure,
                        event.otherPartyName()
                );
            }
            default -> {
                return;
            }
        }

        emailNotificationService.sendEmail(event.recipientEmail(), subject, body);
    }
}
