package com.projects.RideShare.review.dto;

import com.projects.RideShare.review.entity.Review;

import java.time.LocalDateTime;

public record ReviewResponse(
        Long id,
        Long reviewerId,
        String reviewerName,
        Long revieweeId,
        String revieweeName,
        Long rideId,
        int rating,
        String comment,
        LocalDateTime createdAt
) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getReviewer().getId(),
                review.getReviewer().getFullName(),
                review.getReviewee().getId(),
                review.getReviewee().getFullName(),
                review.getRide() != null ? review.getRide().getId() : null,
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
