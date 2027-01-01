package com.madrassa.donation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "auth-user-service", fallbackFactory = AuthUserClientFallbackFactory.class)
public interface AuthUserClient {

    @GetMapping("/api/users/{id}/summary")
    UserSummary getSummary(@PathVariable("id") UUID id);
}
