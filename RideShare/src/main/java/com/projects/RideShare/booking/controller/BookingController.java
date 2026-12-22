package com.projects.RideShare.booking.controller;

import com.projects.RideShare.booking.dto.BookingRequest;
import com.projects.RideShare.booking.dto.BookingResponse;
import com.projects.RideShare.booking.service.BookingService;
import com.projects.RideShare.common.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bookings")
@Tag(name = "Bookings", description = "Book rides and manage passenger/driver booking lifecycle")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @Operation(summary = "Create a new booking request for a ride")
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody BookingRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createBooking(request, authentication.getName()));
    }

    @GetMapping
    @Operation(summary = "List bookings made by the authenticated passenger")
    public PageResponse<BookingResponse> getMyBookings(
            Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return bookingService.getBookingsForUser(authentication.getName(), pageable);
    }

    @GetMapping("/driver")
    @Operation(summary = "List booking requests for rides owned by the authenticated driver")
    public PageResponse<BookingResponse> getDriverBookings(
            Authentication authentication,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return bookingService.getBookingsForDriver(authentication.getName(), pageable);
    }

    @PutMapping("/{id}/approve")
    @Operation(summary = "Approve a pending booking (driver only)")
    public BookingResponse approveBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.approveBooking(id, authentication.getName());
    }

    @PutMapping("/{id}/reject")
    @Operation(summary = "Reject a pending booking and release seats (driver only)")
    public BookingResponse rejectBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.rejectBooking(id, authentication.getName());
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a pending or approved booking and release seats (passenger or driver)")
    public BookingResponse cancelBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.cancelBooking(id, authentication.getName());
    }

    @PutMapping("/{id}/complete")
    @Operation(summary = "Mark an approved booking as completed (driver only)")
    public BookingResponse completeBooking(@PathVariable Long id, Authentication authentication) {
        return bookingService.completeBooking(id, authentication.getName());
    }
}
