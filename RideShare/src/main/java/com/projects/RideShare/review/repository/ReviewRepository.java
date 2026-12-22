package com.projects.RideShare.review.repository;

import com.projects.RideShare.review.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @Override
    @EntityGraph(attributePaths = {"reviewer", "reviewee", "ride"})
    Page<Review> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"reviewer", "reviewee", "ride"})
    Page<Review> findByRevieweeId(Long revieweeId, Pageable pageable);

    @EntityGraph(attributePaths = {"reviewer", "reviewee", "ride"})
    Optional<Review> findWithDetailsById(Long id);

    boolean existsByReviewerIdAndRideId(Long reviewerId, Long rideId);
}
