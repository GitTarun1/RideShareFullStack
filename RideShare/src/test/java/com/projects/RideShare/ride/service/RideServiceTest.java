package com.projects.RideShare.ride.service;

import com.projects.RideShare.common.exception.ForbiddenException;
import com.projects.RideShare.ride.dto.RideRequest;
import com.projects.RideShare.ride.entity.Ride;
import com.projects.RideShare.ride.repository.RideRepository;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RideServiceTest {

    @Mock
    private RideRepository rideRepository;
    @Mock
    private UserService userService;

    @InjectMocks
    private RideService rideService;

    @Test
    void updateAndDeleteRequireOwner() {
        User owner = new User();
        owner.setId(1L);
        owner.setEmail("owner@example.com");
        owner.setRole(Role.USER);

        Ride ride = new Ride();
        ride.setDriver(owner);

        when(rideRepository.findWithDriverById(5L)).thenReturn(Optional.of(ride));

        RideRequest req = new RideRequest(
                "A", "B", 2, new BigDecimal("100.00"), "Swift", LocalDateTime.now().plusDays(2)
        );

        assertThatThrownBy(() -> rideService.updateRide(5L, req, "other@example.com"))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> rideService.deleteRide(5L, "other@example.com"))
                .isInstanceOf(ForbiddenException.class);
    }
}
