package com.projects.RideShare.common.config;

import com.projects.RideShare.booking.entity.Booking;
import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.review.entity.Review;
import com.projects.RideShare.review.repository.ReviewRepository;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Component
@Profile("dev")
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final UserRepository userRepository;
    private final RideRepository rideRepository;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final PasswordEncoder passwordEncoder;

    public DatabaseSeeder(
            UserRepository userRepository,
            RideRepository rideRepository,
            BookingRepository bookingRepository,
            ReviewRepository reviewRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.rideRepository = rideRepository;
        this.bookingRepository = bookingRepository;
        this.reviewRepository = reviewRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already contains data; skipping dev seed.");
            return;
        }

        log.info("Seeding development database data...");

        User tarun = createUser("Tarun K. Chintalapudi", "tarunk.chintalapudi@gmail.com");
        User amit = createUser("Amit Sharma", "amit@example.com");
        User priya = createUser("Priya Patel", "priya@example.com");
        User rohit = createUser("Rohit Verma", "rohit@example.com");
        userRepository.saveAll(List.of(tarun, amit, priya, rohit));

        LocalDateTime recentlyDeparted = LocalDateTime.now().minusHours(2).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);

        Ride ride1 = createRide(amit, "Gurgaon Hub", "Noida Cyber City", 3, new BigDecimal("150.00"), "Honda City", recentlyDeparted);
        Ride ride2 = createRide(priya, "Delhi Airport", "Connaught Place", 2, new BigDecimal("200.00"), "Maruti Swift", tomorrow.plusDays(1).withHour(14).withMinute(30));
        Ride ride3 = createRide(rohit, "Noida Sector 62", "Jaipur Central", 4, new BigDecimal("650.00"), "Hyundai Creta", tomorrow.plusDays(2).withHour(6).withMinute(0));
        Ride ride4 = createRide(amit, "Gurgaon Sector 56", "Delhi University", 4, new BigDecimal("120.00"), "Honda City", tomorrow.withHour(16).withMinute(30));
        rideRepository.saveAll(List.of(ride1, ride2, ride3, ride4));

        Booking booking1 = new Booking();
        booking1.setRide(ride1);
        booking1.setPassenger(priya);
        booking1.setSeatsBooked(1);
        booking1.setBookingStatus(BookingStatus.COMPLETED);

        Booking booking2 = new Booking();
        booking2.setRide(ride1);
        booking2.setPassenger(rohit);
        booking2.setSeatsBooked(1);
        booking2.setBookingStatus(BookingStatus.COMPLETED);

        Booking booking3 = new Booking();
        booking3.setRide(ride2);
        booking3.setPassenger(tarun);
        booking3.setSeatsBooked(1);
        booking3.setBookingStatus(BookingStatus.PENDING);

        bookingRepository.saveAll(List.of(booking1, booking2, booking3));

        Review review1 = createReview(priya, amit, ride1, 5, "Very safe driver, reached on time!");
        Review review2 = createReview(rohit, amit, ride1, 4, "Nice clean car and friendly behavior.");
        reviewRepository.saveAll(List.of(review1, review2));

        log.info("Development database seeded with {} users, {} rides, {} bookings, {} reviews.",
                userRepository.count(), rideRepository.count(), bookingRepository.count(), reviewRepository.count());
    }

    private User createUser(String fullName, String email) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode("Password123!"));
        user.setRole(Role.USER);
        return user;
    }

    private Ride createRide(
            User driver,
            String source,
            String destination,
            int availableSeats,
            BigDecimal pricePerSeat,
            String vehicleName,
            LocalDateTime departureTime) {
        Ride ride = new Ride();
        ride.setDriver(driver);
        ride.setSource(source);
        ride.setDestination(destination);
        ride.setAvailableSeats(availableSeats);
        ride.setPricePerSeat(pricePerSeat);
        ride.setVehicleName(vehicleName);
        ride.setDepartureTime(departureTime);
        return ride;
    }

    private Review createReview(User reviewer, User reviewee, Ride ride, int rating, String comment) {
        Review review = new Review();
        review.setReviewer(reviewer);
        review.setReviewee(reviewee);
        review.setRide(ride);
        review.setRating(rating);
        review.setComment(comment);
        return review;
    }
}
