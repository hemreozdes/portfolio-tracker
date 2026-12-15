package com.hemreozdes.portfoliotracker.common.error;

import org.springframework.http.HttpStatus;

/**
 * Machine-readable error code contract for API clients.
 * Each module defines its own codes as an enum implementing this interface (e.g. PortfolioErrorCode).
 *
 * Design rationale (GRASP - Information Expert): the error code itself knows best which HTTP status
 * it maps to, so an inconsistent pairing such as "404 exception + 409 code" is impossible by design.
 * Protected Variations: new modules add new codes; the exception handler never changes.
 */
public interface ErrorCode {

    /** Constant text sent in the "code" field, e.g. "PORTFOLIO_NOT_FOUND". Never changed later (API contract). */
    String code();

    /** HTTP status returned for this error code. */
    HttpStatus status();
}