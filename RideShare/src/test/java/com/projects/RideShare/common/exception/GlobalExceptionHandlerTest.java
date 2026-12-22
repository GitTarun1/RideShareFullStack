package com.projects.RideShare.common.exception;

import com.projects.RideShare.common.dto.ApiErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unknownUrlReturns404() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/does-not-exist");
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "does-not-exist", null);

        ResponseEntity<ApiErrorResponse> response = handler.handleNotFound(ex, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().status()).isEqualTo(404);
    }

    @Test
    void wrongHttpMethodReturns405() {
        MockHttpServletRequest req = new MockHttpServletRequest("DELETE", "/rides/1");
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException("DELETE");

        ResponseEntity<ApiErrorResponse> response = handler.handleMethodNotAllowed(ex, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody().status()).isEqualTo(405);
    }

    @Test
    void malformedJsonReturns400() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/rides");
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "Malformed JSON",
                new MockHttpInputMessage("{bad json".getBytes(StandardCharsets.UTF_8))
        );

        ResponseEntity<ApiErrorResponse> response = handler.handleMalformedJson(ex, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).contains("Malformed JSON");
    }

    @Test
    void missingParameterReturns400() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/rides");
        MissingServletRequestParameterException ex = new MissingServletRequestParameterException("source", "String");

        ResponseEntity<ApiErrorResponse> response = handler.handleMissingParam(ex, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().status()).isEqualTo(400);
    }
}
