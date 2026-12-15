package com.hemreozdes.portfoliotracker.common.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the error code contract. No Spring context; runs in milliseconds.
 */
class CommonErrorCodeTest {

    @Test
    @DisplayName("S0-1 K2: every code equals its enum name and is ASCII UPPER_SNAKE_CASE")
    void S0_1_K2_codeFormat_equalsEnumNameAndAsciiUpperCase() {
        for (CommonErrorCode errorCode : CommonErrorCode.values()) {
            assertThat(errorCode.code())
                    .isEqualTo(errorCode.name())
                    // ASCII only: the Turkish locale's dotted/dotless i case mapping can never corrupt a code
                    .matches("[A-Z][A-Z0-9_]*");
        }
    }

    @Test
    @DisplayName("S0-1 K2: technical codes carry the correct HTTP status")
    void S0_1_K2_technicalCodes_carryCorrectHttpStatus() {
        assertThat(CommonErrorCode.VALIDATION_FAILED.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(CommonErrorCode.MALFORMED_REQUEST.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(CommonErrorCode.INTERNAL_ERROR.status()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}