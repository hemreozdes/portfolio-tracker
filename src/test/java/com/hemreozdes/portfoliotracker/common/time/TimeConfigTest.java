package com.hemreozdes.portfoliotracker.common.time;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the application clock is independent of the environment. No Spring context is started
 * (plain unit test: fast, and the package-private clock() is reachable from the same package).
 */
class TimeConfigTest {

    @Test
    @DisplayName("S0-1 K2: application clock is UTC regardless of host settings")
    void S0_1_K2_clock_isUtc() {
        assertThat(new TimeConfig().clock().getZone()).isEqualTo(ZoneOffset.UTC);
    }
}