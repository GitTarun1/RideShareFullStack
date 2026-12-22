package com.projects.RideShare.booking;

import com.projects.RideShare.booking.dto.BookingRequest;
import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.booking.service.BookingService;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.entity.RideStatus;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.jwt.secret=dGhpcy1pcy1hLXRlc3QtMjU2LWJpdC1zZWNyZXQta2V5LTEyMzQ1Njc4OTA=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "app.mail.enabled=false"
})
class ConcurrentBookingIntegrationTest {

    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    static {
        mysql.start();
    }

    @Autowired
    private BookingService bookingService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RideRepository rideRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void onlyOneUserGetsTheLastSeatWhenManyRequestSimultaneously() throws InterruptedException {
        User driver = createAndSaveUser("Driver", "concurrent-driver@example.com");

        int contenders = 10;
        List<User> passengers = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            passengers.add(createAndSaveUser("Passenger " + i, "concurrent-p" + i + "@example.com"));
        }

        Ride ride = new Ride();
        ride.setDriver(driver);
        ride.setSource("Origin");
        ride.setDestination("Destination");
        ride.setAvailableSeats(1);
        ride.setPricePerSeat(new BigDecimal("250.00"));
        ride.setVehicleName("Sedan");
        ride.setDepartureTime(LocalDateTime.now().plusDays(1));
        ride.setStatus(RideStatus.ACTIVE);
        Ride savedRide = rideRepository.saveAndFlush(ride);

        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(contenders);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Throwable> unexpectedErrors = Collections.synchronizedList(new ArrayList<>());

        try (ExecutorService pool = Executors.newFixedThreadPool(contenders)) {
            for (User passenger : passengers) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        startGate.await();
                        bookingService.createBooking(new BookingRequest(savedRide.getId(), 1), passenger.getEmail());
                        successes.incrementAndGet();
                    } catch (ConflictException ex) {
                        conflicts.incrementAndGet();
                    } catch (Throwable ex) {
                        unexpectedErrors.add(ex);
                    } finally {
                        done.countDown();
                    }
                });
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startGate.countDown();
            assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        }

        Ride reloadedRide = rideRepository.findById(savedRide.getId()).orElseThrow();
        int activeBookings = bookingRepository.findByRideIdAndBookingStatusIn(
                savedRide.getId(),
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED)
        ).size();

        assertThat(unexpectedErrors).isEmpty();
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(contenders - 1);
        assertThat(reloadedRide.getAvailableSeats()).isZero();
        assertThat(activeBookings).isEqualTo(1);
    }

    @Test
    void sameUserCannotCreateDuplicateActiveBookingsWhenRequestingSimultaneously() throws InterruptedException {
        User driver = createAndSaveUser("Driver", "dup-driver@example.com");
        User passenger = createAndSaveUser("Passenger", "dup-passenger@example.com");

        Ride ride = new Ride();
        ride.setDriver(driver);
        ride.setSource("Origin");
        ride.setDestination("Destination");
        ride.setAvailableSeats(10);
        ride.setPricePerSeat(new BigDecimal("200.00"));
        ride.setVehicleName("Hatchback");
        ride.setDepartureTime(LocalDateTime.now().plusDays(1));
        ride.setStatus(RideStatus.ACTIVE);
        Ride savedRide = rideRepository.saveAndFlush(ride);

        int attempts = 10;
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(attempts);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Throwable> unexpectedErrors = Collections.synchronizedList(new ArrayList<>());

        try (ExecutorService pool = Executors.newFixedThreadPool(attempts)) {
            for (int i = 0; i < attempts; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        startGate.await();
                        bookingService.createBooking(new BookingRequest(savedRide.getId(), 1), passenger.getEmail());
                        successes.incrementAndGet();
                    } catch (ConflictException ex) {
                        conflicts.incrementAndGet();
                    } catch (Throwable ex) {
                        unexpectedErrors.add(ex);
                    } finally {
                        done.countDown();
                    }
                });
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startGate.countDown();
            assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        }

        Ride reloadedRide = rideRepository.findById(savedRide.getId()).orElseThrow();
        int activeBookings = bookingRepository.findByRideIdAndBookingStatusIn(
                savedRide.getId(),
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED)
        ).size();

        assertThat(unexpectedErrors).isEmpty();
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(attempts - 1);
        assertThat(reloadedRide.getAvailableSeats()).isEqualTo(9);
        assertThat(activeBookings).isEqualTo(1);
    }

    @Test
    void databaseConstraintPreventsDuplicateActiveBookingsButAllowsCancelledHistory() {
        User driver = createAndSaveUser("Driver", "db-dup-driver@example.com");
        User passenger = createAndSaveUser("Passenger", "db-dup-passenger@example.com");

        Ride ride = new Ride();
        ride.setDriver(driver);
        ride.setSource("Origin");
        ride.setDestination("Destination");
        ride.setAvailableSeats(5);
        ride.setPricePerSeat(new BigDecimal("180.00"));
        ride.setVehicleName("SUV");
        ride.setDepartureTime(LocalDateTime.now().plusDays(1));
        ride.setStatus(RideStatus.ACTIVE);
        Ride savedRide = rideRepository.saveAndFlush(ride);

        Booking firstActive = new Booking();
        firstActive.setRide(savedRide);
        firstActive.setPassenger(passenger);
        firstActive.setSeatsBooked(1);
        firstActive.setBookingStatus(BookingStatus.PENDING);
        bookingRepository.saveAndFlush(firstActive);

        Booking secondActive = new Booking();
        secondActive.setRide(savedRide);
        secondActive.setPassenger(passenger);
        secondActive.setSeatsBooked(1);
        secondActive.setBookingStatus(BookingStatus.APPROVED);
        assertThatThrownBy(() -> bookingRepository.saveAndFlush(secondActive))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Historical cancelled rows must still be permitted
        Booking cancelled = new Booking();
        cancelled.setRide(savedRide);
        cancelled.setPassenger(passenger);
        cancelled.setSeatsBooked(1);
        cancelled.setBookingStatus(BookingStatus.CANCELLED);
        assertThat(bookingRepository.saveAndFlush(cancelled).getId()).isNotNull();
    }

    private User createAndSaveUser(String fullName, String email) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword("hashed-password");
        user.setRole(Role.USER);
        return userRepository.saveAndFlush(user);
    }
}
