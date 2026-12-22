package com.projects.RideShare.ride.controller;

import com.projects.RideShare.common.dto.PageResponse;
import com.projects.RideShare.ride.dto.RideRequest;
import com.projects.RideShare.ride.dto.RideResponse;
import com.projects.RideShare.ride.service.RideService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/rides")
@Validated
@Tag(name = "Rides", description = "Publish, search, update, and delete rides")
public class RideController {

    private final RideService rideService;

    public RideController(RideService rideService) {
        this.rideService = rideService;
    }

    @PostMapping
    @Operation(summary = "Publish a new ride")
    public ResponseEntity<RideResponse> createRide(
            @Valid @RequestBody RideRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rideService.createRide(request, authentication.getName()));
    }

    @GetMapping
    @Operation(summary = "List and filter rides with pagination")
    public PageResponse<RideResponse> getRides(
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @Min(1) Integer minSeats,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal maxPrice,
            @PageableDefault(size = 10, sort = "departureTime", direction = Sort.Direction.ASC) Pageable pageable) {
        return rideService.searchRides(source, destination, date, minSeats, maxPrice, pageable);
    }

    @GetMapping("/search")
    @Operation(summary = "Search rides with flexible filters and pagination")
    public PageResponse<RideResponse> searchRides(
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @Min(1) Integer minSeats,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal maxPrice,
            @PageableDefault(size = 10, sort = "departureTime", direction = Sort.Direction.ASC) Pageable pageable) {
        return rideService.searchRides(source, destination, date, minSeats, maxPrice, pageable);
    }

    @GetMapping("/mine")
    @Operation(summary = "Get rides published by the authenticated driver")
    public PageResponse<RideResponse> getMyRides(
            Authentication authentication,
            @PageableDefault(size = 10, sort = "departureTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return rideService.getMyRides(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single ride by ID")
    public RideResponse getRideById(@PathVariable Long id) {
        return rideService.getRideById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a ride owned by the authenticated driver")
    public RideResponse updateRide(
            @PathVariable Long id,
            @Valid @RequestBody RideRequest request,
            Authentication authentication) {
        return rideService.updateRide(id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a ride owned by the authenticated driver")
    public ResponseEntity<Void> deleteRide(
            @PathVariable Long id,
            Authentication authentication) {
        rideService.deleteRide(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
