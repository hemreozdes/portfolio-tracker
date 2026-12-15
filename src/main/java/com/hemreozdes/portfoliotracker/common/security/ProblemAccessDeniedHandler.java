package com.hemreozdes.portfoliotracker.common.security;

import com.hemreozdes.portfoliotracker.common.error.ProblemDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns a 403 ProblemDetail and distinguishes two cases:
 * - CSRF rejection (token missing/mismatched): AUTH_CSRF_INVALID; the client can refresh and get a new token.
 * - Permission rejection (identity present, role insufficient): AUTH_ACCESS_DENIED.
 * A single type check (not a chain). If a third case appears, switch to Spring's
 * DelegatingAccessDeniedHandler (type-based mapping).
 */
@Component
class ProblemAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemAccessDeniedHandler.class);

    private final ProblemResponseWriter writer;

    ProblemAccessDeniedHandler(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        if (accessDeniedException instanceof CsrfException) {
            // The token value is never logged; only the path
            log.info("CSRF rejected path={}", request.getRequestURI());
            writer.write(response, ProblemDetails.of(SecurityErrorCode.AUTH_CSRF_INVALID,
                    "Security token is invalid or missing. Refresh the page and try again.",
                    request.getRequestURI()));
            return;
        }
        // Permission rejection is security-relevant: info level. Username is not logged (personal data)
        log.info("Access denied path={}", request.getRequestURI());
        writer.write(response, ProblemDetails.of(SecurityErrorCode.AUTH_ACCESS_DENIED,
                "You do not have permission to perform this action.", request.getRequestURI()));
    }
}