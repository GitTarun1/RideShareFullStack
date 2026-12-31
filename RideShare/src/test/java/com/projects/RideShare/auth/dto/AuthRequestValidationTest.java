package com.projects.RideShare.auth.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "tarun@example.com",
            "user.name+tag@sub.domain.co.in",
            "driver123@gmail.com"
    })
    void acceptsValidEmails(String email) {
        assertThat(validator.validate(new LoginRequest(email, "Password123!"))).isEmpty();
        assertThat(validator.validate(new RegisterRequest("Tarun", email, "Password123!"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "test@abc",
            "test@domain.",
            "has space@example.com",
            "@example.com",
            "test@.com"
    })
    void rejectsInvalidEmails(String email) {
        Set<ConstraintViolation<LoginRequest>> loginViolations =
                validator.validate(new LoginRequest(email, "Password123!"));
        Set<ConstraintViolation<RegisterRequest>> registerViolations =
                validator.validate(new RegisterRequest("Tarun", email, "Password123!"));

        assertThat(loginViolations).isNotEmpty();
        assertThat(registerViolations).isNotEmpty();
    }

    @Test
    void rejectsBlankEmail() {
        assertThat(validator.validate(new LoginRequest("   ", "Password123!"))).isNotEmpty();
    }
}
