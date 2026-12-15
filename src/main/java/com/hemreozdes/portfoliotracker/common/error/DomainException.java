package com.hemreozdes.portfoliotracker.common.error;

import java.util.Objects;

/**
 * The single exception type for business rule violations.
 * The HTTP status comes from the carried ErrorCode, not from the exception type, so an inconsistent
 * pairing such as "404 exception + 409 code" cannot be built.
 *
 * Extends RuntimeException: Spring's @Transactional rolls back only on unchecked exceptions by default,
 * so a violated business rule automatically undoes half-finished database changes.
 *
 * final: no subclasses, so a "one subclass per error type" hierarchy cannot creep back in over time.
 */
public final class DomainException extends RuntimeException {

    private final ErrorCode errorCode; // single source of the client-facing code and HTTP status

    /**
     * @param errorCode error code; status and "code" field are read from it
     * @param detail    human-readable explanation sent to the client. Must NOT contain personal data;
     *                  technical info such as a record id is fine.
     */
    public DomainException(ErrorCode errorCode, String detail) {
        super(detail); // detail becomes the Throwable message → also visible in logs
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        if (detail == null || detail.isBlank()) {
            // An error without explanation produces a meaningless response; catch it at development time
            throw new IllegalArgumentException("detail must not be blank");
        }
    }

    /** Error code: the handler reads the HTTP status and the "code" field from here. */
    public ErrorCode errorCode() {
        return errorCode;
    }

    /** Explanation sent to the client (same as the Throwable message). */
    public String detail() {
        return getMessage();
    }
}