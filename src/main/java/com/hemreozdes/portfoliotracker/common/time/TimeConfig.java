package com.hemreozdes.portfoliotracker.common.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Single source of "now" for the whole application.
 * Rule R7 (ArchUnit, S0-2): code never calls Instant.now() / LocalDateTime.now(); it reads the injected Clock.
 * Why: tests can pin a fixed instant (e.g. the "no future-dated transaction" rule, K9), and results
 * no longer depend on the host machine's clock or time-zone setting.
 */
@Configuration(proxyBeanMethods = false) // beans don't call each other; no CGLIB proxy needed, faster startup
public class TimeConfig {

    /** Timestamps are stored in UTC (§3): the host's time-zone setting cannot change the result. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}