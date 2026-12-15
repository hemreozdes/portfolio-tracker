package com.hemreozdes.portfoliotracker.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Converts every REST error into one format: RFC 9457 ProblemDetail + a "code" field.
 *
 * GRASP - Pure Fabrication: a purely technical responsibility with no counterpart in the domain.
 * Protected Variations: this class does not change when modules add new ErrorCodes.
 * ProblemDetail creation is delegated to the ProblemDetails factory (shared format with the security layer).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** A single field violation. The rejected value is deliberately OMITTED: it could be sensitive (e.g. a password). */
    public record FieldViolation(String field, String message) {
    }

    // ---------------------------------------------------------------- business rule errors

    /** Business rule violation: status and code come from the exception's ErrorCode (polymorphism, no instanceof). */
    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ProblemDetail> handleDomain(DomainException ex, HttpServletRequest request) {
        ErrorCode errorCode = ex.errorCode();
        ProblemDetail problem = ProblemDetails.of(errorCode, ex.detail(), request.getRequestURI());
        // 4xx is an expected flow: debug level keeps logs small. Only code and path are logged, no personal data.
        log.debug("Business rule violation code={} path={}", errorCode.code(), request.getRequestURI());
        return ResponseEntity.status(errorCode.status()).body(problem);
    }

    // ---------------------------------------------------------------- security exceptions

    /**
     * Do NOT swallow security exceptions; rethrow them so Spring Security decides 401/403.
     * Without this method the catch-all below would turn them into 500 and silently break authorization.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void rethrowSecurity(RuntimeException ex) {
        throw ex;
    }

    // ---------------------------------------------------------------- unexpected errors

    /**
     * Last line of defence: every unanticipated error becomes 500.
     * The client receives only a generic message and an errorId; details and stack trace stay in the server log.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        String errorId = UUID.randomUUID().toString();
        CommonErrorCode errorCode = CommonErrorCode.INTERNAL_ERROR;
        ProblemDetail problem = ProblemDetails.of(errorCode,
                "An unexpected error occurred. Please share the error ID with support.", request.getRequestURI());
        problem.setProperty(ProblemDetails.ERROR_ID, errorId);
        log.error("Unexpected error errorId={} path={}", errorId, request.getRequestURI(), ex); // stack trace here only
        return ResponseEntity.status(errorCode.status()).body(problem);
    }

    // ---------------------------------------------------------------- Spring MVC errors

    /** @Valid violation: 400 + which field is invalid and why. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        CommonErrorCode errorCode = CommonErrorCode.VALIDATION_FAILED;
        ProblemDetail problem = ProblemDetails.of(errorCode, "Request fields are invalid.", null); // instance filled below
        List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldViolation(fe.getField(),
                        Objects.requireNonNullElse(fe.getDefaultMessage(), "invalid")))
                .toList();
        problem.setProperty(ProblemDetails.ERRORS, violations);
        return handleExceptionInternal(ex, problem, headers, errorCode.status(), request);
    }

    /** Unreadable body (broken JSON, wrong type): the parser's internal message is NEVER sent to the client. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        CommonErrorCode errorCode = CommonErrorCode.MALFORMED_REQUEST;
        ProblemDetail problem = ProblemDetails.of(errorCode, "Request body could not be read.", null);
        return handleExceptionInternal(ex, problem, headers, errorCode.status(), request);
    }

    /**
     * Every error produced by Spring MVC passes through here (404, 405, 415 and the two methods above).
     * If there is no code it is derived from the HTTP status (HTTP_404); if there is no instance the request path is added.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        // instanceof is deliberate: Spring's signature types the body as Object, so polymorphism is not possible
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            if (problem.getProperties() == null || !problem.getProperties().containsKey(ProblemDetails.CODE)) {
                problem.setProperty(ProblemDetails.CODE, "HTTP_" + statusCode.value());
            }
            if (problem.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
                problem.setInstance(ProblemDetails.safeUri(servletRequest.getRequest().getRequestURI()));
            }
            log.debug("Request error status={} code={}", statusCode.value(), problem.getProperties().get(ProblemDetails.CODE));
        }
        return response;
    }
}