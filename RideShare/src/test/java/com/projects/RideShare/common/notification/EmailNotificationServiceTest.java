package com.projects.RideShare.common.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailNotificationServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void skipsSendingWhenDisabled() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationService service = new EmailNotificationService(provider, false, "noreply@rideshare.local");

        service.sendEmail("to@example.com", "Subject", "Body");

        verify(provider, never()).getIfAvailable();
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsEmailWhenEnabledAndSenderAvailable() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        EmailNotificationService service = new EmailNotificationService(provider, true, "noreply@rideshare.local");
        service.sendEmail("to@example.com", "Hello", "Test body");

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void swallowsMailFailureSoBookingDoesNotFail() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        EmailNotificationService service = new EmailNotificationService(provider, true, "noreply@rideshare.local");

        assertThatCode(() -> service.sendEmail("to@example.com", "Hello", "Test body"))
                .doesNotThrowAnyException();
    }
}
