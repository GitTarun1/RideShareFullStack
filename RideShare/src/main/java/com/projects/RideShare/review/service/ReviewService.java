package com.projects.RideShare.review.service;

import com.projects.RideShare.booking.entity.BookingStatus;
import com.projects.RideShare.booking.repository.BookingRepository;
import com.projects.RideShare.common.dto.PageResponse;
import com.projects.RideShare.common.exception.BadRequestException;
import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.common.exception.ResourceNotFoundException;
import com.projects.RideShare.review.dto.ReviewRequest;
import com.projects.RideShare.review.dto.ReviewResponse;
import com.projects.RideShare.review.entity.Review;
import com.projects.RideShare.review.repository.ReviewRepository;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private static final List<BookingStatus> ELIGIBLE_STATUSES =
            List.of(BookingStatus.APPROVED, BookingStatus.COMPLETED);

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final RideRepository rideRepository;
    private final UserService userService;

    public ReviewService(
            ReviewRepository reviewRepository,
            BookingRepository bookingRepository,
            RideRepository rideRepository,
            UserService userService) {
        this.reviewRepository = reviewRepository;
        this.bookingRepository = bookingRepository;
        this.rideRepository = rideRepository;
        this.userService = userService;
    }

    @Transactional
    public ReviewResponse createReview(ReviewRequest request, String reviewerEmail) {
        User reviewer = userService.findEntityByEmail(reviewerEmail);
        User reviewee = userService.findEntityById(request.revieweeId());

        if (reviewer.getId().equals(reviewee.getId())) {
            throw new BadRequestException("You cannot review yourself");
        }

        boolean eligible = bookingRepository.existsEligibleBookingForReview(
                reviewer.getId(),
                reviewee.getId(),
                ELIGIBLE_STATUSES
        );
        if (!eligible) {
            throw new ForbiddenException(
                    "You can only review drivers after an approved or completed booking with them");
        }

        Ride ride = null;
        if (request.rideId() != null) {
            ride = rideRepository.findWithDriverById(request.rideId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));
            if (!ride.getDriver().getId().equals(reviewee.getId())) {
                throw new BadRequestException("The specified ride does not belong to the selected driver");
            }
            boolean bookedThatRide = bookingRepository.existsByPassengerIdAndRideIdAndBookingStatusIn(
                    reviewer.getId(),
                    ride.getId(),
                    ELIGIBLE_STATUSES
            );
            if (!bookedThatRide) {
                throw new ForbiddenException("You do not have an approved or completed booking for this ride");
            }
        }

        Review review = new Review();
        review.setReviewer(reviewer);
        review.setReviewee(reviewee);
        review.setRide(ride);
        review.setRating(request.rating());
        review.setComment(request.comment().trim());

        Review saved = reviewRepository.save(review);
        log.info("Review {} created by user {} for user {}", saved.getId(), reviewer.getId(), reviewee.getId());
        return ReviewResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getReviews(Long revieweeId, Pageable pageable) {
        Page<Review> page = (revieweeId != null)
                ? reviewRepository.findByRevieweeId(revieweeId, pageable)
                : reviewRepository.findAll(pageable);
        return PageResponse.from(page.map(ReviewResponse::from));
    }

    @Transactional
    public void deleteReview(Long reviewId, String requesterEmail) {
        Review review = reviewRepository.findWithDetailsById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        if (!review.getReviewer().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ForbiddenException("You can only delete your own reviews");
        }

        reviewRepository.delete(review);
        log.info("Review {} deleted by {}", reviewId, requesterEmail);
    }
}
