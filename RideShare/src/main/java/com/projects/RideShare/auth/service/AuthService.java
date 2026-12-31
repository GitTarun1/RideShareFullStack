package com.projects.RideShare.auth.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.projects.RideShare.auth.dto.AuthResponse;
import com.projects.RideShare.auth.dto.GoogleLoginRequest;
import com.projects.RideShare.auth.dto.LoginRequest;
import com.projects.RideShare.auth.dto.RegisterRequest;
import com.projects.RideShare.common.exception.BadRequestException;
import com.projects.RideShare.common.exception.ConflictException;
import com.projects.RideShare.common.exception.UnauthorizedException;
import com.projects.RideShare.common.security.JwtService;
import com.projects.RideShare.user.dto.UserProfileResponse;
import com.projects.RideShare.user.entity.Role;
import com.projects.RideShare.user.entity.User;
import com.projects.RideShare.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";
    private static final GsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String googleClientId;
    private final GoogleIdTokenVerifier googleVerifier;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.google.client-id:}") String googleClientId) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.googleClientId = normalizeClientId(googleClientId);
        // Reuse a single thread-safe verifier so Google's public signing certs stay cached
        this.googleVerifier = this.googleClientId.isBlank()
                ? null
                : new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), JSON_FACTORY)
                        .setAudience(Collections.singletonList(this.googleClientId))
                        .build();
    }

    private static String normalizeClientId(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2
                && ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'")))) {
            return trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        // Role is always assigned on the server; clients cannot self-assign privileged roles
        user.setRole(Role.USER);

        User saved = userRepository.save(user);
        log.info("Registered new user id={}", saved.getId());
        return createAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS_MESSAGE));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new UnauthorizedException(INVALID_CREDENTIALS_MESSAGE);
        }

        return createAuthResponse(user);
    }

    @Transactional
    public AuthResponse googleLogin(GoogleLoginRequest request) {
        if (googleVerifier == null) {
            throw new BadRequestException("Google OAuth2 is not configured on the server");
        }

        try {
            GoogleIdToken idToken = googleVerifier.verify(request.idToken());
            if (idToken == null) {
                logVerificationFailure(request.idToken());
                throw new UnauthorizedException("Invalid Google ID token");
            }

            GoogleIdToken.Payload payload = idToken.getPayload();
            String rawEmail = payload.getEmail();
            if (rawEmail == null || rawEmail.isBlank() || !Boolean.TRUE.equals(payload.getEmailVerified())) {
                throw new UnauthorizedException("Google account email is missing or not verified");
            }

            String email = rawEmail.trim().toLowerCase(Locale.ROOT);
            String name = (String) payload.get("name");

            User user = userRepository.findByEmail(email)
                    .orElseGet(() -> {
                        User newUser = new User();
                        newUser.setEmail(email);
                        newUser.setFullName(name != null && !name.isBlank() ? name.trim() : email.split("@")[0]);
                        newUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
                        newUser.setRole(Role.USER);
                        User saved = userRepository.save(newUser);
                        log.info("Auto-registered Google user id={}", saved.getId());
                        return saved;
                    });

            return createAuthResponse(user);
        } catch (UnauthorizedException | BadRequestException ex) {
            throw ex;
        } catch (GeneralSecurityException | IOException ex) {
            log.warn("Google token verification failed", ex);
            throw new UnauthorizedException("Google authentication failed");
        }
    }

    private void logVerificationFailure(String rawToken) {
        try {
            GoogleIdToken parsed = GoogleIdToken.parse(JSON_FACTORY, rawToken);
            GoogleIdToken.Payload payload = parsed.getPayload();
            long nowSec = System.currentTimeMillis() / 1000L;
            boolean audMatches = payload.getAudienceAsList() != null
                    && payload.getAudienceAsList().contains(googleClientId);
            log.warn("Google ID token rejected: audMatches={}, exp={}, serverTimeSec={}, configuredClientIdLen={}",
                    audMatches,
                    payload.getExpirationTimeSeconds(),
                    nowSec,
                    googleClientId.length());
        } catch (Exception parseEx) {
            log.warn("Google ID token could not be parsed: {}", parseEx.getMessage());
        }
    }

    private AuthResponse createAuthResponse(User user) {
        String token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        return AuthResponse.bearer(token, jwtService.getExpirationMs(), UserProfileResponse.from(user));
    }
}
