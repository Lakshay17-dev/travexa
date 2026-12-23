package com.travexa.common.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionTest {

    @Test
    void shouldCreateNotFoundException() {
        ApiException exception = ApiException.notFound("Trip not found");

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        assertEquals("Trip not found", exception.getMessage());
    }

    @Test
    void shouldCreateBadRequestException() {
        ApiException exception = ApiException.badRequest("Invalid request");

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Invalid request", exception.getMessage());
    }
}
