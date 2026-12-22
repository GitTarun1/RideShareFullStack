package com.projects.RideShare.review.service;

import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.review.dto.ReviewRequest;
import com.projects.RideShare.review.dto.ReviewResponse;
import com.projects.RideShare.review.entity.Review;
import com.projects.RideShare.review.repository.ReviewRepository;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private RideRepository rideRepository;
    @Mock
    private UserService userService;

    @InjectMocks
    private ReviewService reviewService;

    private User driver;
    private User passenger;
    private Ride ride;

    @BeforeEach
    void setUp() {
        driver = new User();
        driver.setId(1L);
        driver.setFullName("Driver");
        driver.setEmail("driver@example.com");
        driver.setRole(Role.USER);

        passenger = new User();
        passenger.setId(2L);
        passenger.setFullName("Passenger");
        passenger.setEmail("passenger@example.com");
        passenger.setRole(Role.USER);

        ride = new Ride();
        ride.setDriver(driver);
    }

    @Test
    void createReviewRequiresCompletedBooking() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(userService.findEntityById(1L)).thenReturn(driver);
        when(rideRepository.findWithDriverById(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(
                2L, null, List.of(BookingStatus.COMPLETED)
        )).thenReturn(false);

        assertThatThrownBy(() -> reviewService.createReview(
                new ReviewRequest(1L, 10L, 5, "Great ride"),
                "passenger@example.com"
        )).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void createReviewRejectsDuplicateReviewForSameRide() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(userService.findEntityById(1L)).thenReturn(driver);
        when(rideRepository.findWithDriverById(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(
                2L, null, List.of(BookingStatus.COMPLETED)
        )).thenReturn(true);
        when(reviewRepository.existsByReviewerIdAndRideId(2L, null)).thenReturn(true);

        assertThatThrownBy(() -> reviewService.createReview(
                new ReviewRequest(1L, 10L, 4, "Second review"),
                "passenger@example.com"
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void createReviewSucceedsForCompletedBooking() {
        when(userService.findEntityByEmail("passenger@example.com")).thenReturn(passenger);
        when(userService.findEntityById(1L)).thenReturn(driver);
        when(rideRepository.findWithDriverById(10L)).thenReturn(Optional.of(ride));
        when(bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(
                2L, null, List.of(BookingStatus.COMPLETED)
        )).thenReturn(true);
        when(reviewRepository.existsByReviewerIdAndRideId(2L, null)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewResponse response = reviewService.createReview(
                new ReviewRequest(1L, 10L, 5, "Safe and punctual"),
                "passenger@example.com"
        );

        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Safe and punctual");
        assertThat(response.revieweeId()).isEqualTo(1L);
    }
}
