package com.hemreozdes.portfoliotracker.common.error;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;

import java.net.URI;

/**
 * Single ProblemDetail factory for all error responses.
 * Used by both the MVC layer (GlobalExceptionHandler) and the security layer (401/403 handlers, step 5),
 * so errors from both layers share one format that changes in one place.
 */
public final class ProblemDetails {

    /** Field clients read as a machine code. */
    public static final String CODE = "code";
    /** Field list for validation errors. */
    public static final String ERRORS = "errors";
    /** Id that links a 500 response to the server log entry. */
    public static final String ERROR_ID = "errorId";

    private ProblemDetails() {
        // static methods only; never instantiated
    }

    /**
     * Builds a ProblemDetail with the code's HTTP status and fills the "code" and (if given) "instance" fields.
     *
     * @param errorCode source of status and code
     * @param detail    client-facing explanation (no personal data)
     * @param path      request path; if null, instance stays empty (can be filled later)
     */
    public static ProblemDetail of(ErrorCode errorCode, String detail, @Nullable String path) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.status(), detail);
        problem.setProperty(CODE, errorCode.code());
        problem.setInstance(safeUri(path));
        return problem;
    }

    /** Returns null if the path is not a valid URI: building an error response must not cause a second error. */
    public static @Nullable URI safeUri(@Nullable String path) {
        if (path == null) {
            return null;
        }
        try {
            return URI.create(path);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}