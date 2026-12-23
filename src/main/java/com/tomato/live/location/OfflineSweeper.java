package com.tomato.live.location;

import java.time.Instant;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;

@Configuration
@EnableScheduling
class OfflineSweeper {
    private final RiderLocationStore store;

    OfflineSweeper(RiderLocationStore store) { this.store = store; }

    @Scheduled(fixedDelay = 10_000)
    void sweep() { store.removeStale(Instant.now()); }
}
