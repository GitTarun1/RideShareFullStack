package com.projects.RideShare.booking.event;

import com.projects.RideShare.common.notification.EmailNotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BookingNotificationListenerTest {

    @Test
    void listenerRunsAsyncAfterCommit() throws NoSuchMethodException {
        Method method = BookingNotificationListener.class.getMethod(
                "handleBookingNotification",
                BookingNotificationEvent.class
        );

        assertThat(method.isAnnotationPresent(Async.class)).isTrue();
        TransactionalEventListener listener = method.getAnnotation(TransactionalEventListener.class);
        assertThat(listener).isNotNull();
        assertThat(listener.phase()).isEqualTo(TransactionPhase.AFTER_COMMIT);
    }

    @Test
    void sendsExpectedEmailsForAllBookingEvents() {
        EmailNotificationService emailService = mock(EmailNotificationService.class);
        BookingNotificationListener listener = new BookingNotificationListener(emailService);
        LocalDateTime departure = LocalDateTime.of(2026, 12, 25, 9, 30);

        listener.handleBookingNotification(new BookingNotificationEvent(
                BookingNotificationEvent.Type.REQUESTED, 1L, "driver@example.com",
                "Driver", "Passenger", "Gurgaon", "Noida", departure, 1
        ));
        verify(emailService).sendEmail(
                eq("driver@example.com"),
                contains("New seat request"),
                contains("Passenger")
        );

        listener.handleBookingNotification(new BookingNotificationEvent(
                BookingNotificationEvent.Type.APPROVED, 2L, "passenger@example.com",
                "Passenger", "Driver", "Gurgaon", "Noida", departure, 1
        ));
        verify(emailService).sendEmail(
                eq("passenger@example.com"),
                contains("approved"),
                contains("approved")
        );

        listener.handleBookingNotification(new BookingNotificationEvent(
                BookingNotificationEvent.Type.REJECTED, 3L, "passenger@example.com",
                "Passenger", "Driver", "Gurgaon", "Noida", departure, 1
        ));
        verify(emailService).sendEmail(
                eq("passenger@example.com"),
                contains("rejected"),
                contains("could not accept")
        );

        listener.handleBookingNotification(new BookingNotificationEvent(
                BookingNotificationEvent.Type.CANCELLED, 4L, "passenger@example.com",
                "Passenger", "Driver", "Gurgaon", "Noida", departure, 1
        ));
        verify(emailService).sendEmail(
                eq("passenger@example.com"),
                contains("cancelled"),
                contains("cancelled")
        );
    }
}
