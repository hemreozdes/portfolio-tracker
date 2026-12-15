package com.hemreozdes.portfoliotracker.common.security;

import com.hemreozdes.portfoliotracker.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

/**
 * Error codes produced by the security chain. Authentication is infrastructure, independent of modules,
 * so it lives in common (rule R5: common depends on no module).
 * Package-private: only the handlers in this package use it.
 */
enum SecurityErrorCode implements ErrorCode {

    AUTH_UNAUTHENTICATED(HttpStatus.UNAUTHORIZED), // no or invalid identity → 401
    AUTH_ACCESS_DENIED(HttpStatus.FORBIDDEN),      // identity present, permission missing → 403
    AUTH_CSRF_INVALID(HttpStatus.FORBIDDEN);       // CSRF token missing or mismatched → 403 (separate from permission)

    private final HttpStatus status;

    SecurityErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}