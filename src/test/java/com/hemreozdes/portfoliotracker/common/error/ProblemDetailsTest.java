package com.hemreozdes.portfoliotracker.common.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the shared ProblemDetail factory. No Spring context.
 */
class ProblemDetailsTest {

    @Test
    @DisplayName("S0-1 K2: factory fills status, detail, code and instance")
    void S0_1_K2_factory_fillsAllFields() {
        ProblemDetail problem = ProblemDetails.of(CommonErrorCode.VALIDATION_FAILED, "Field is invalid.", "/api/x");

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getDetail()).isEqualTo("Field is invalid.");
        assertThat(problem.getProperties()).containsEntry(ProblemDetails.CODE, "VALIDATION_FAILED");
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/x"));
    }

    @Test
    @DisplayName("S0-1 K2: invalid or null path leaves instance empty without throwing")
    void S0_1_K2_invalidPath_leavesInstanceEmpty() {
        assertThat(ProblemDetails.safeUri("invalid path {}")).isNull(); // space and braces are not valid in a URI
        assertThat(ProblemDetails.safeUri(null)).isNull();
    }
}