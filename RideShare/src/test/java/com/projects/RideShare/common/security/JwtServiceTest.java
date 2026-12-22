package com.projects.RideShare.common.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_BASE64_SECRET =
            Base64.getEncoder().encodeToString("this-is-a-very-strong-256-bit-secret-key!".getBytes());

    @Test
    void generatesAndValidatesJwtUsingJjwt013Api() {
        JwtService jwtService = new JwtService(VALID_BASE64_SECRET, 60_000L);

        String token = jwtService.generateToken("user@example.com", "USER");

        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("user@example.com");
        assertThat(jwtService.parseClaims(token).get("role", String.class)).isEqualTo("USER");
    }

    @Test
    void rejectsShortOrBlankSecret() {
        assertThatThrownBy(() -> new JwtService("short", 60_000L))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("", 60_000L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = new JwtService(VALID_BASE64_SECRET, 60_000L);
        String token = jwtService.generateToken("user@example.com", "USER");

        assertThat(jwtService.validateToken(token + "tampered")).isFalse();
    }
}
