package com.hemreozdes.portfoliotracker.common.security;

import com.hemreozdes.portfoliotracker.common.error.ProblemDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns a 401 ProblemDetail when an unauthenticated request reaches a protected resource.
 * Replaces Spring's default (redirect to a login page or the browser password pop-up).
 */
@Component
class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(ProblemAuthenticationEntryPoint.class);

    private final ProblemResponseWriter writer;

    ProblemAuthenticationEntryPoint(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // The exception message is written neither to the client nor to the log: it may contain credential details
        log.debug("Authentication required path={}", request.getRequestURI());
        writer.write(response, ProblemDetails.of(SecurityErrorCode.AUTH_UNAUTHENTICATED,
                "You must sign in to perform this action.", request.getRequestURI()));
    }
}