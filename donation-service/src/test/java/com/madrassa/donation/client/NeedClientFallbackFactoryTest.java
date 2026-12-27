package com.madrassa.donation.client;

import com.madrassa.donation.exception.ApiException;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NeedClientFallbackFactoryTest {

    private final NeedClientFallbackFactory factory = new NeedClientFallbackFactory();

    private Request request() {
        return Request.create(Request.HttpMethod.GET, "http://need-service/api/needs/1", Collections.emptyMap(),
                null, StandardCharsets.UTF_8, null);
    }

    @Test
    void notFoundCause_becomesNotFound() {
        FeignException cause = new FeignException.NotFound("404", request(), null, null);
        ApiException ex = assertThrows(ApiException.class, () -> factory.create(cause).getNeed(UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void anyOtherCause_becomesServiceUnavailable() {
        ApiException ex = assertThrows(ApiException.class,
                () -> factory.create(new IllegalStateException("circuit ouvert")).getNeed(UUID.randomUUID()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }
}