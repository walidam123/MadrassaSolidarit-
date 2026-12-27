package com.madrassa.media.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;

/** Client OpenFeign vers auth-user-service : repasse la structure en PENDING si ses justificatifs PDF changent. */
@FeignClient(name = "auth-user-service", fallbackFactory = AuthStructureClientFallbackFactory.class)
public interface AuthStructureClient {

    @PostMapping("/api/users/me/structure/revalidate")
    void requestRevalidation();
}
