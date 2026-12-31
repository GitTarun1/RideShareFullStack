package com.projects.RideShare.auth.service;

import com.projects.RideShare.auth.dto.AuthResponse;
import com.projects.RideShare.auth.dto.GoogleLoginRequest;
import com.projects.RideShare.auth.dto.LoginRequest;
import com.projects.RideShare.auth.dto.RegisterRequest;
import com.projects.RideShare.common.exception.BadRequestException;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.UnauthorizedException;
import com.projects.RideShare.common.security.JwtService;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        String secret = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
        JwtService jwtService = new JwtService(secret, 3600_000L);
        authService = new AuthService(userRepository, passwordEncoder, jwtService, "");
    }

    @Test
    void registerAlwaysAssignsUserRoleAndHashesPassword() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        AuthResponse response = authService.register(
                new RegisterRequest("Alice Smith", "  ALICE@example.com ", "Password123!")
        );

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("alice@example.com");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPassword()).isNotEqualTo("Password123!");
        assertThat(passwordEncoder.matches("Password123!", saved.getPassword())).isTrue();
        assertThat(response.token()).isNotBlank();
        assertThat(response.user().role()).isEqualTo(Role.USER.name());
    }

    @Test
    void registerThrowsConflictOnDuplicateEmail() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Alice", "alice@example.com", "Password123!")
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void loginReturnsSameMessageForUnknownEmailAndWrongPassword() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        User user = new User();
        user.setId(2L);
        user.setFullName("Bob");
        user.setEmail("bob@example.com");
        user.setPassword(passwordEncoder.encode("CorrectPass1!"));
        user.setRole(Role.USER);
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@example.com", "whatever1")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");

        assertThatThrownBy(() -> authService.login(new LoginRequest("bob@example.com", "wrongpass1")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void googleLoginThrowsBadRequestWhenClientIdNotConfigured() {
        assertThatThrownBy(() -> authService.googleLogin(new GoogleLoginRequest("some-token")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not configured");
    }
}
