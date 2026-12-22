package com.projects.RideShare.auth.dto;

import com.projects.RideShare.user.dto.UserProfileResponse;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserProfileResponse user
) {
    public static AuthResponse bearer(String token, long expiresInMs, UserProfileResponse user) {
        return new AuthResponse(token, "Bearer", expiresInMs, user);
    }
}
