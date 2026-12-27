package com.madrassa.analytics.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** Fallback gracieux : le dashboard continue de repondre avec ses snapshots locaux meme si need-service est arrete. */
@Component
public class NeedStatsClientFallbackFactory implements FallbackFactory<NeedStatsClient> {

    private static final Logger log = LoggerFactory.getLogger(NeedStatsClientFallbackFactory.class);

    @Override
    public NeedStatsClient create(Throwable cause) {
        return () -> {
            log.debug("need-service indisponible pour /api/needs/stats, repli sur snapshots locaux : {}",
                    cause.toString());
            return NeedStatsClient.NeedStatsSummary.empty();
        };
    }
}
