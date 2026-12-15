package com.hemreozdes.portfoliotracker.common.error;

import org.springframework.http.HttpStatus;

/**
 * Purely technical error codes that belong to no module.
 * Rule (§6): common holds no domain codes; codes like "portfolio not found" live in their own module.
 */
public enum CommonErrorCode implements ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),           // request fields failed validation rules
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),           // body could not be read (broken JSON, wrong type)
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);    // unexpected error; details only in the server log

    private final HttpStatus status;

    CommonErrorCode(HttpStatus status) {
        this.status = status;
    }

    /** The code is the enum constant's name: no hand-written text, so no typo risk. */
    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}