package com.hemreozdes.portfoliotracker.common.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Contract tests for DomainException. No Spring context.
 */
class DomainExceptionTest {

    @Test
    @DisplayName("S0-1 K2: exception carries code, status and detail")
    void S0_1_K2_exception_carriesCodeStatusAndDetail() {
        DomainException ex = new DomainException(CommonErrorCode.VALIDATION_FAILED, "Field is invalid.");

        assertThat(ex.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
        assertThat(ex.errorCode().status()).isEqualTo(HttpStatus.BAD_REQUEST); // status comes from the code
        assertThat(ex.detail()).isEqualTo("Field is invalid.");
        assertThat(ex.getMessage()).isEqualTo("Field is invalid."); // same message shows in logs
    }

    @Test
    @DisplayName("S0-1 K2: exception is unchecked, so @Transactional rolls back")
    void S0_1_K2_exception_isUncheckedSoRollbackTriggers() {
        assertThat(new DomainException(CommonErrorCode.INTERNAL_ERROR, "x"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("S0-1 K2: exception without a code is rejected")
    void S0_1_K2_exceptionWithoutCode_isRejected() {
        assertThatThrownBy(() -> new DomainException(null, "detail"))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("errorCode");
    }

    @Test
    @DisplayName("S0-1 K2: exception without a detail is rejected")
    void S0_1_K2_exceptionWithoutDetail_isRejected() {
        assertThatThrownBy(() -> new DomainException(CommonErrorCode.INTERNAL_ERROR, "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("detail");
    }
}