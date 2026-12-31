package com.projects.RideShare.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LoginRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Please provide a valid email address")
        @Pattern(
                regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$",
                message = "Please provide a valid email address"
        )
        String email,

        @NotBlank(message = "Password is required")
        String password
) {
}
